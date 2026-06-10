package com.Miproyecto.ZFlow.workflow.application.service;

import com.Miproyecto.ZFlow.auth.domain.model.Departamento;
import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.DepartamentoRepository;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.documental.domain.model.Documento;
import com.Miproyecto.ZFlow.documental.domain.repository.DocumentoRepository;
import com.Miproyecto.ZFlow.shared.model.AccionAuditoria;
import com.Miproyecto.ZFlow.shared.model.TipoEntidadAuditoria;
import com.Miproyecto.ZFlow.shared.service.AuditoriaService;
import com.Miproyecto.ZFlow.workflow.application.dto.CompletarPasoRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.CreateTramiteRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.TramiteResponse;
import com.Miproyecto.ZFlow.workflow.domain.model.*;
import com.Miproyecto.ZFlow.workflow.domain.repository.PoliticaRepository;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.Miproyecto.ZFlow.workflow.application.event.WorkflowStepChangedEvent;
import com.Miproyecto.ZFlow.workflow.infrastructure.client.IaServiceClient;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TramiteService {

    private final TramiteRepository tramiteRepository;
    private final PoliticaRepository politicaRepository;
    private final UsuarioRepository usuarioRepository;
    private final DepartamentoRepository departamentoRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final IaServiceClient iaServiceClient;
    private final DocumentoRepository documentoRepository;
    private final AuditoriaService auditoriaService;

    // ── Instanciar ────────────────────────────────────────────────────────────

    public TramiteResponse instanciar(CreateTramiteRequest req, String clienteId) {
        Politica p = politicaRepository.findById(req.getPoliticaId())
            .orElseThrow(() -> new ResourceNotFoundException("Política no encontrada"));

        if (p.getEstado() != EstadoPolitica.ACTIVA) {
            throw new BusinessRuleException("No se puede iniciar un trámite sobre una política que no esté ACTIVA");
        }

        String xml = p.getDiagramaBpmn();
        if (xml == null || xml.isBlank()) {
            throw new BusinessRuleException("La política no posee un diagrama de enrutamiento");
        }

        String primerPasoId = BpmnEngine.getFirstActivityId(xml);
        Actividad primerPaso = p.getActividades().stream()
            .filter(a -> a.getActividadId().equals(primerPasoId))
            .findFirst()
            .orElse(null);

        String laneName = primerPaso != null ? primerPaso.getLaneName() : null;

        List<HistorialPaso> hist = new ArrayList<>();
        List<String> pasosActivos = new ArrayList<>();
        EstadoTramite estadoTramite = EstadoTramite.EN_PROCESO;

        if ("Cliente".equalsIgnoreCase(laneName)) {
            Map<String, Object> formValues = req.getDatosFormulario();

            // Store the first step as completed by the client
            hist.add(HistorialPaso.builder()
                .actividadId(primerPasoId)
                .estado(EstadoPaso.COMPLETADO)
                .inicio(Instant.now())
                .fin(Instant.now())
                .laneName(laneName)
                .funcionarioId(clienteId)
                .datosFormulario(formValues)
                .build());

            // Move to the next step
            String sigPasoId = BpmnEngine.getNextActivityId(xml, primerPasoId, formValues);
            if (sigPasoId == null || BpmnEngine.isEndEvent(xml, sigPasoId)) {
                estadoTramite = EstadoTramite.COMPLETADO;
            } else {
                // Check if the next node is a parallel fork
                pasosActivos = activarNodo(sigPasoId, xml, p, hist);
            }
        } else {
            // Standard flow: lands in the first activity (which is not Cliente)
            pasosActivos = activarNodo(primerPasoId, xml, p, hist);
        }

        Tramite t = Tramite.builder()
            .id(req.getId() != null && !req.getId().isBlank() ? req.getId() : null)
            .politicaId(p.getId())
            .clienteId(clienteId)
            .estado(estadoTramite)
            .pasoActual(pasosActivos)
            .s3Bucket("zflow-tramite-" + UUID.randomUUID())
            .historial(hist)
            .build();

        Tramite guardado = tramiteRepository.save(t);
        publicarEventosPasos(guardado, p);

        // Fetch client details for response
        String clienteNombre = null;
        String clienteEmail = null;
        Usuario clienteObj = usuarioRepository.findById(clienteId).orElse(null);
        if (clienteObj != null) {
            clienteNombre = clienteObj.getNombre();
            clienteEmail = clienteObj.getEmail();
        }

        // Return response for the first active step (or "Finalizado")
        String firstActiveId = guardado.getPasoActual().isEmpty() ? null : guardado.getPasoActual().get(0);
        String pasoNombre = firstActiveId != null ? getPasoNombre(p, firstActiveId) : "Finalizado";
        String finalLane = firstActiveId != null ? getLaneDeActividad(p, firstActiveId) : null;
        String prioStr = null;
        Integer prioScore = null;
        if (firstActiveId != null) {
            var prio = iaServiceClient.getPrioridad(Instant.now(), null, null, pasoNombre, firstActiveId);
            prioStr = prio.getPrioridad();
            prioScore = prio.getScore();
        }
        return TramiteResponse.from(guardado, p.getNombre(), firstActiveId, pasoNombre, finalLane, prioStr, prioScore, clienteNombre, clienteEmail);
    }

    // ── Completar Paso ────────────────────────────────────────────────────────

    public TramiteResponse completarPaso(String id, CompletarPasoRequest req, String usuarioId) {
        Tramite t = tramiteRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Trámite no encontrado"));

        if (t.getEstado() != EstadoTramite.EN_PROCESO) {
            throw new BusinessRuleException("El trámite no se encuentra en curso");
        }

        Politica p = politicaRepository.findById(t.getPoliticaId())
            .orElseThrow(() -> new ResourceNotFoundException("Política no encontrada"));

        String xml = p.getDiagramaBpmn();
        String actividadCompletadaId = req.getActividadId();

        // Validate the completed activity is actually active
        if (!t.getPasoActual().contains(actividadCompletadaId)) {
            throw new BusinessRuleException("La actividad '" + actividadCompletadaId + "' no está activa en este trámite");
        }

        // Find the open history entry for this activity
        HistorialPaso pasoActualHist = t.getHistorial().stream()
            .filter(h -> h.getActividadId().equals(actividadCompletadaId) && h.getFin() == null)
            .findFirst()
            .orElseThrow(() -> new BusinessRuleException("Paso actual no encontrado en el historial o ya cerrado"));

        // ── Authorization checks ──
        Actividad actActual = p.getActividades().stream()
            .filter(a -> a.getActividadId().equals(actividadCompletadaId))
            .findFirst()
            .orElse(null);

        if (actActual == null) {
            throw new BusinessRuleException("Actividad no encontrada en la política");
        }

        validarAutorizacion(actActual, usuarioId, t);

        // Record completion
        String deptoId = null;
        Usuario actualUser = usuarioRepository.findById(usuarioId).orElse(null);
        if (actualUser != null) {
            deptoId = actualUser.getDepartamentoId();
        }

        pasoActualHist.setFin(Instant.now());
        pasoActualHist.setFuncionarioId(usuarioId);
        pasoActualHist.setEstado(EstadoPaso.COMPLETADO);
        pasoActualHist.setDatosFormulario(req.getDatosFormulario());
        pasoActualHist.setDepartamentoId(deptoId);

        // Remove completed activity from active steps
        t.getPasoActual().remove(actividadCompletadaId);

        // Determine the next node from the completed activity
        String sigPasoId = BpmnEngine.getNextActivityId(xml, actividadCompletadaId, req.getDatosFormulario());

        if (sigPasoId == null || BpmnEngine.isEndEvent(xml, sigPasoId)) {
            // Reached an end event from this branch
            if (t.getPasoActual().isEmpty()) {
                // All branches done → workflow complete
                t.setEstado(EstadoTramite.COMPLETADO);
            }
            // else: other parallel branches are still active, wait for them
        } else if (BpmnEngine.isParallelGateway(xml, sigPasoId)) {
            // The next node is a parallel gateway — determine if Fork or Join
            List<String> incomingSources = BpmnEngine.getGatewayIncomingSources(xml, sigPasoId);
            List<String> outgoingTargets = BpmnEngine.getGatewayOutgoingTargets(xml, sigPasoId);

            if (incomingSources.size() > 1 && outgoingTargets.size() == 1) {
                // ── JOIN: Wait for all incoming branches ──
                boolean allBranchesComplete = incomingSources.stream().allMatch(sourceId ->
                    t.getHistorial().stream().anyMatch(h ->
                        h.getActividadId().equals(sourceId)
                        && h.getEstado() == EstadoPaso.COMPLETADO
                        && h.getFin() != null
                    )
                );

                if (allBranchesComplete) {
                    // All branches joined — advance past the gateway
                    String postJoinId = outgoingTargets.get(0);
                    if (BpmnEngine.isEndEvent(xml, postJoinId)) {
                        if (t.getPasoActual().isEmpty()) {
                            t.setEstado(EstadoTramite.COMPLETADO);
                        }
                    } else {
                        List<String> nuevosPasos = activarNodo(postJoinId, xml, p, t.getHistorial());
                        t.getPasoActual().addAll(nuevosPasos);
                    }
                }
                // else: still waiting for other branches — do nothing
            } else if (outgoingTargets.size() > 1) {
                // ── FORK: Activate all outgoing branches ──
                List<String> nuevosPasos = activarNodo(sigPasoId, xml, p, t.getHistorial());
                t.getPasoActual().addAll(nuevosPasos);
            } else {
                // Single-in single-out gateway — pass through
                String postGwId = outgoingTargets.isEmpty() ? null : outgoingTargets.get(0);
                if (postGwId != null && !BpmnEngine.isEndEvent(xml, postGwId)) {
                    List<String> nuevosPasos = activarNodo(postGwId, xml, p, t.getHistorial());
                    t.getPasoActual().addAll(nuevosPasos);
                } else if (t.getPasoActual().isEmpty()) {
                    t.setEstado(EstadoTramite.COMPLETADO);
                }
            }
        } else {
            // ── Standard step: activate next activity ──
            List<String> nuevosPasos = activarNodo(sigPasoId, xml, p, t.getHistorial());
            t.getPasoActual().addAll(nuevosPasos);
        }

        Tramite guardado = tramiteRepository.save(t);
        publicarEventosPasos(guardado, p);

        auditoriaService.registrar(
            AccionAuditoria.COMPLETAR_TAREA,
            TipoEntidadAuditoria.TRAMITE,
            id,
            Map.of("actividadId", req.getActividadId())
        );

        // Fetch client details for response
        String clienteNombre = null;
        String clienteEmail = null;
        Usuario clienteObj = usuarioRepository.findById(guardado.getClienteId()).orElse(null);
        if (clienteObj != null) {
            clienteNombre = clienteObj.getNombre();
            clienteEmail = clienteObj.getEmail();
        }

        // Return response for the first remaining active step
        String firstActiveId = guardado.getPasoActual().isEmpty() ? null : guardado.getPasoActual().get(0);
        String pasoNombre = firstActiveId != null ? getPasoNombre(p, firstActiveId) : "Finalizado";
        String finalLane = firstActiveId != null ? getLaneDeActividad(p, firstActiveId) : null;
        String prioStr = null;
        Integer prioScore = null;
        if (firstActiveId != null) {
            Instant inicio = guardado.getHistorial().stream()
                .filter(h -> h.getActividadId().equals(firstActiveId) && h.getFin() == null)
                .map(HistorialPaso::getInicio)
                .findFirst()
                .orElse(Instant.now());
            var prio = iaServiceClient.getPrioridad(inicio, null, null, pasoNombre, firstActiveId);
            prioStr = prio.getPrioridad();
            prioScore = prio.getScore();
        }
        return TramiteResponse.from(guardado, p.getNombre(), firstActiveId, pasoNombre, finalLane, prioStr, prioScore, clienteNombre, clienteEmail);
    }

    // ── Queries (Flat-Mapping) ────────────────────────────────────────────────

    public List<TramiteResponse> getResponsesForIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        List<Tramite> tramites = tramiteRepository.findAllById(ids);
        Map<String, Tramite> map = new HashMap<>();
        for (Tramite t : tramites) {
            map.put(t.getId(), t);
        }
        List<TramiteResponse> responses = new ArrayList<>();
        for (String id : ids) {
            Tramite t = map.get(id);
            if (t != null) {
                responses.addAll(toFlatResponses(t));
            }
        }
        return responses;
    }

    public List<TramiteResponse> listAll() {
        return tramiteRepository.findAll().stream()
            .flatMap(t -> toFlatResponses(t).stream())
            .toList();
    }

    public List<TramiteResponse> listByCliente(String clienteId) {
        return tramiteRepository.findByClienteId(clienteId, org.springframework.data.domain.Pageable.unpaged()).stream()
            .flatMap(t -> toFlatResponses(t).stream())
            .toList();
    }

    public List<TramiteResponse> listForUser(String userId, boolean isAdmin, boolean isCliente) {
        if (isCliente) {
            return listByCliente(userId);
        }
        if (isAdmin) {
            return listAll();
        }

        Usuario user = usuarioRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

        String deptName = null;
        if (user.getDepartamentoId() != null) {
            deptName = departamentoRepository.findById(user.getDepartamentoId())
                .map(Departamento::getNombre)
                .orElse(null);
        }

        final String finalDeptName = deptName;

        return tramiteRepository.findAll().stream()
            .filter(t -> t.getEstado() == EstadoTramite.EN_PROCESO)
            .flatMap(t -> toFlatResponsesForUser(t, user, finalDeptName).stream())
            .toList();
    }

    public TramiteResponse getById(String id) {
        Tramite t = tramiteRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Trámite no encontrado"));
        List<TramiteResponse> responses = toFlatResponses(t);
        return responses.isEmpty() ? toSingleResponse(t) : responses.get(0);
    }

    // ── Cancel ────────────────────────────────────────────────────────────────

    public void cancelar(String id, String clienteId) {
        Tramite t = tramiteRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Trámite no encontrado"));

        if (!t.getClienteId().equals(clienteId)) {
            throw new BusinessRuleException("No tienes permisos sobre este trámite");
        }

        boolean funcionarioActuo = t.getHistorial().stream()
            .anyMatch(h -> h.getFuncionarioId() != null);

        if (funcionarioActuo) {
            throw new BusinessRuleException("No se puede cancelar el trámite una vez que un funcionario ha intervenido");
        }

        t.setEstado(EstadoTramite.CANCELADO);
        tramiteRepository.save(t);
    }

    // ── Node activation (handles Fork transparently) ─────────────────────────

    /**
     * Activates a node. If the node is a parallel fork gateway, recursively
     * activates all its outgoing branches. Returns the list of activity IDs
     * that were activated (added to pasoActual).
     */
    private List<String> activarNodo(String nodeId, String xml, Politica p, List<HistorialPaso> historial) {
        List<String> activated = new ArrayList<>();

        if (BpmnEngine.isParallelGateway(xml, nodeId)) {
            // Fork gateway — activate all outgoing targets
            List<String> targets = BpmnEngine.getGatewayOutgoingTargets(xml, nodeId);
            for (String targetId : targets) {
                activated.addAll(activarNodo(targetId, xml, p, historial));
            }
        } else if (!BpmnEngine.isEndEvent(xml, nodeId)) {
            // Regular activity — create a history entry and mark as active
            Actividad act = p.getActividades().stream()
                .filter(a -> a.getActividadId().equals(nodeId))
                .findFirst()
                .orElse(null);
            String actLane = act != null ? act.getLaneName() : null;
            String actDeptId = null;
            if (actLane != null) {
                actDeptId = departamentoRepository.findByNombre(actLane)
                    .map(Departamento::getId)
                    .orElse(null);
            }
            historial.add(HistorialPaso.builder()
                .actividadId(nodeId)
                .estado(EstadoPaso.PAUSADO)
                .inicio(Instant.now())
                .laneName(actLane)
                .departamentoId(actDeptId)
                .build());
            activated.add(nodeId);
        }

        return activated;
    }

    // ── Flat-mapping helpers ─────────────────────────────────────────────────

    private TramiteResponse buildResponse(Tramite t, String politicaNombre, String pasoActualId, String pasoActualNombre, String pasoActualLaneName, String prioridad, Integer prioridadScore) {
        String clienteNombre = null;
        String clienteEmail = null;
        Usuario clienteObj = usuarioRepository.findById(t.getClienteId()).orElse(null);
        if (clienteObj != null) {
            clienteNombre = clienteObj.getNombre();
            clienteEmail = clienteObj.getEmail();
        }
        return TramiteResponse.from(t, politicaNombre, pasoActualId, pasoActualNombre, pasoActualLaneName, prioridad, prioridadScore, clienteNombre, clienteEmail);
    }

    /**
     * Produces one TramiteResponse per active step in pasoActual.
     * If pasoActual is empty (completed/cancelled), returns a single response.
     */
    private List<TramiteResponse> toFlatResponses(Tramite t) {
        Politica p = politicaRepository.findById(t.getPoliticaId()).orElse(null);
        String pNombre = p != null ? p.getNombre() : "Política eliminada";

        if (t.getPasoActual() == null || t.getPasoActual().isEmpty()) {
            return List.of(buildResponse(t, pNombre, null, "Finalizado", null, null, null));
        }

        List<TramiteResponse> responses = new ArrayList<>();
        for (String pasoId : t.getPasoActual()) {
            String pasoNombre = p != null ? getPasoNombre(p, pasoId) : pasoId;
            String laneName = p != null ? getLaneDeActividad(p, pasoId) : null;
            
            Instant inicio = t.getHistorial().stream()
                .filter(h -> h.getActividadId().equals(pasoId) && h.getFin() == null)
                .map(HistorialPaso::getInicio)
                .findFirst()
                .orElse(t.getUpdatedAt() != null ? t.getUpdatedAt() : Instant.now());
                
            var prio = iaServiceClient.getPrioridad(inicio, null, null, pasoNombre, pasoId);
            
            responses.add(buildResponse(t, pNombre, pasoId, pasoNombre, laneName, prio.getPrioridad(), prio.getScore()));
        }
        return responses;
    }

    /**
     * Flat-maps a tramite into responses filtered by user authorization.
     * Each active step the user is authorized for produces a separate response.
     */
    private List<TramiteResponse> toFlatResponsesForUser(Tramite t, Usuario user, String deptName) {
        if (t.getPasoActual() == null || t.getPasoActual().isEmpty()) return List.of();

        Politica p = politicaRepository.findById(t.getPoliticaId()).orElse(null);
        if (p == null) return List.of();

        String pNombre = p.getNombre();
        List<TramiteResponse> responses = new ArrayList<>();

        for (String pasoId : t.getPasoActual()) {
            Actividad act = p.getActividades().stream()
                .filter(a -> a.getActividadId().equals(pasoId))
                .findFirst()
                .orElse(null);
            if (act == null) continue;

            if (isUserAuthorizedForActividad(act, user, deptName, t)) {
                String pasoNombre = getPasoNombre(p, pasoId);
                String laneName = act.getLaneName();
                
                Instant inicio = t.getHistorial().stream()
                    .filter(h -> h.getActividadId().equals(pasoId) && h.getFin() == null)
                    .map(HistorialPaso::getInicio)
                    .findFirst()
                    .orElse(t.getUpdatedAt() != null ? t.getUpdatedAt() : Instant.now());
                    
                var prio = iaServiceClient.getPrioridad(inicio, user.getId(), null, pasoNombre, pasoId);
                
                responses.add(buildResponse(t, pNombre, pasoId, pasoNombre, laneName, prio.getPrioridad(), prio.getScore()));
            }
        }
        return responses;
    }

    private TramiteResponse toSingleResponse(Tramite t) {
        Politica p = politicaRepository.findById(t.getPoliticaId()).orElse(null);
        String pNombre = p != null ? p.getNombre() : "Política eliminada";
        String firstId = (t.getPasoActual() != null && !t.getPasoActual().isEmpty()) ? t.getPasoActual().get(0) : null;
        String pasoNombre = (firstId != null && p != null) ? getPasoNombre(p, firstId) : "Finalizado";
        String laneName = (firstId != null && p != null) ? getLaneDeActividad(p, firstId) : null;
        String prioStr = null;
        Integer prioScore = null;
        if (firstId != null) {
            Instant inicio = t.getHistorial().stream()
                .filter(h -> h.getActividadId().equals(firstId) && h.getFin() == null)
                .map(HistorialPaso::getInicio)
                .findFirst()
                .orElse(Instant.now());
            var prio = iaServiceClient.getPrioridad(inicio, null, null, pasoNombre, firstId);
            prioStr = prio.getPrioridad();
            prioScore = prio.getScore();
        }
        return buildResponse(t, pNombre, firstId, pasoNombre, laneName, prioStr, prioScore);
    }

    // ── Authorization ─────────────────────────────────────────────────────────

    private boolean isUserAuthorizedForActividad(Actividad act, Usuario user, String deptName, Tramite t) {
        // Check override first
        if (act.getResponsableId() != null && !act.getResponsableId().isBlank()) {
            return user.getId().equals(act.getResponsableId());
        }

        String lane = act.getLaneName();
        if (lane == null || lane.isBlank()) return true;

        if ("Cliente".equalsIgnoreCase(lane)) {
            return user.getId().equals(t.getClienteId());
        }
        if (user.getRol() == Rol.JEFE && "Jefe".equalsIgnoreCase(lane)) {
            String prevDeptId = null;
            for (int i = t.getHistorial().size() - 1; i >= 0; i--) {
                HistorialPaso hp = t.getHistorial().get(i);
                if (hp.getFin() != null && hp.getDepartamentoId() != null) {
                    prevDeptId = hp.getDepartamentoId();
                    break;
                }
            }
            if (prevDeptId != null) {
                return prevDeptId.equals(user.getDepartamentoId());
            }
            return true;
        }
        return lane.equalsIgnoreCase(deptName);
    }

    private void validarAutorizacion(Actividad actActual, String usuarioId, Tramite t) {
        if (actActual.getResponsableId() != null && !actActual.getResponsableId().isBlank()) {
            if (!usuarioId.equals(actActual.getResponsableId())) {
                throw new BusinessRuleException("Esta tarea está asignada específicamente a otro usuario");
            }
        } else {
            String laneName = actActual.getLaneName();
            if (laneName != null && !laneName.isBlank()) {
                if ("Cliente".equalsIgnoreCase(laneName)) {
                    if (!usuarioId.equals(t.getClienteId())) {
                        throw new BusinessRuleException("Solo el cliente que inició el trámite puede completar este paso");
                    }
                } else if ("Jefe".equalsIgnoreCase(laneName)) {
                    Usuario user = usuarioRepository.findById(usuarioId)
                        .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
                    if (user.getRol() != Rol.JEFE) {
                        throw new BusinessRuleException("Solo un usuario con rol JEFE puede completar este paso");
                    }
                    String prevDeptId = null;
                    for (int i = t.getHistorial().size() - 1; i >= 0; i--) {
                        HistorialPaso hp = t.getHistorial().get(i);
                        if (hp.getFin() != null && hp.getDepartamentoId() != null) {
                            prevDeptId = hp.getDepartamentoId();
                            break;
                        }
                    }
                    if (prevDeptId != null && !prevDeptId.equals(user.getDepartamentoId())) {
                        throw new BusinessRuleException("Solo el jefe del departamento que procesó el paso anterior puede realizar esta acción");
                    }
                } else {
                    Usuario user = usuarioRepository.findById(usuarioId)
                        .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
                    Optional<Departamento> deptOpt = departamentoRepository.findByNombre(laneName);
                    if (deptOpt.isPresent()) {
                        if (!deptOpt.get().getId().equals(user.getDepartamentoId())) {
                            throw new BusinessRuleException("No perteneces al departamento requerido: " + laneName);
                        }
                    }
                }
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String getPasoNombre(Politica p, String pasoId) {
        return p.getActividades().stream()
            .filter(a -> a.getActividadId().equals(pasoId))
            .map(Actividad::getNombre)
            .findFirst()
            .orElse(pasoId);
    }

    private String getLaneDeActividad(Politica p, String actividadId) {
        return p.getActividades().stream()
            .filter(a -> a.getActividadId().equals(actividadId))
            .map(Actividad::getLaneName)
            .findFirst()
            .orElse(null);
    }

    // ── Event publishing (one event per active branch) ────────────────────────

    private void publicarEventosPasos(Tramite tramite, Politica politica) {
        if (tramite.getEstado() == EstadoTramite.COMPLETADO) {
            eventPublisher.publishEvent(WorkflowStepChangedEvent.builder()
                .tramiteId(tramite.getId())
                .clienteId(tramite.getClienteId())
                .esFinalizado(true)
                .build());
            return;
        }

        // Publish one event per active step (parallel branches get individual notifications)
        for (String pasoId : tramite.getPasoActual()) {
            Actividad act = politica.getActividades().stream()
                .filter(a -> a.getActividadId().equals(pasoId))
                .findFirst()
                .orElse(null);

            String activeLane = act != null ? act.getLaneName() : null;
            String activeDeptId = null;
            if (activeLane != null) {
                activeDeptId = departamentoRepository.findByNombre(activeLane)
                    .map(Departamento::getId)
                    .orElse(null);
            }
            String activeRespId = act != null ? act.getResponsableId() : null;

            eventPublisher.publishEvent(WorkflowStepChangedEvent.builder()
                .tramiteId(tramite.getId())
                .clienteId(tramite.getClienteId())
                .actividadId(pasoId)
                .laneName(activeLane)
                .departamentoId(activeDeptId)
                .responsableId(activeRespId)
                .esFinalizado(false)
                .build());
        }
    }

    public String obtenerDatosFormularioConsolidadosJson(String tramiteId) {
        Tramite t = tramiteRepository.findById(tramiteId)
            .orElseThrow(() -> new ResourceNotFoundException("Trámite no encontrado: " + tramiteId));

        java.util.Map<String, Object> consolidados = new java.util.HashMap<>();
        for (HistorialPaso paso : t.getHistorial()) {
            if (paso.getDatosFormulario() != null) {
                consolidados.putAll(paso.getDatosFormulario());
            }
        }

        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(consolidados);
        } catch (Exception e) {
            log.error("Error al serializar datos del formulario consolidados a JSON", e);
            return "{}";
        }
    }

    public com.Miproyecto.ZFlow.workflow.infrastructure.client.IaServiceClient.SugerenciaPoliticaResponse sugerirPolitica(byte[] audioBytes, String contentType) {
        List<Politica> activas = politicaRepository.findByEstado(EstadoPolitica.ACTIVA);

        List<java.util.Map<String, String>> politicasSimplificadas = activas.stream()
            .map(p -> java.util.Map.of(
                "id", p.getId(),
                "nombre", p.getNombre(),
                "descripcion", p.getDescripcion() != null ? p.getDescripcion() : ""
            ))
            .toList();

        String politicasJson;
        try {
            politicasJson = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(politicasSimplificadas);
        } catch (Exception e) {
            log.error("Error al serializar políticas para sugerir", e);
            politicasJson = "[]";
        }

        return iaServiceClient.sugerirPolitica(audioBytes, contentType, politicasJson);
    }

    public String transcribir(byte[] audioBytes, String contentType) {
        return iaServiceClient.transcribirAudio(audioBytes, contentType);
    }

    public Map<String, Object> obtenerDiagnosticoIa(String tramiteId) {
        Tramite t = tramiteRepository.findById(tramiteId)
            .orElseThrow(() -> new ResourceNotFoundException("Trámite no encontrado"));

        Politica p = politicaRepository.findById(t.getPoliticaId())
            .orElseThrow(() -> new ResourceNotFoundException("Política no encontrada"));

        String activeStepId = t.getPasoActual().isEmpty() ? null : t.getPasoActual().get(0);
        if (activeStepId == null) {
            throw new BusinessRuleException("El trámite se encuentra finalizado.");
        }

        Actividad act = p.getActividades().stream()
            .filter(a -> a.getActividadId().equals(activeStepId))
            .findFirst()
            .orElse(null);

        String laneName = act != null ? act.getLaneName() : null;
        String deptId = null;
        if (laneName != null) {
            deptId = departamentoRepository.findByNombre(laneName)
                .map(Departamento::getId)
                .orElse(null);
        }

        // 1. Carga raw
        int cargaRaw = 0;
        if (deptId != null) {
            final String finalDeptId = deptId;
            cargaRaw = (int) tramiteRepository.findAll().stream()
                .filter(tr -> tr.getEstado() == EstadoTramite.EN_PROCESO)
                .filter(tr -> tr.getHistorial().stream().anyMatch(h -> h.getFin() == null && finalDeptId.equals(h.getDepartamentoId())))
                .count();
        }

        // 2. Horas raw
        HistorialPaso activePaso = t.getHistorial().stream()
            .filter(h -> h.getActividadId().equals(activeStepId) && h.getFin() == null)
            .findFirst()
            .orElse(null);
        double horasRaw = 0.0;
        if (activePaso != null && activePaso.getInicio() != null) {
            horasRaw = java.time.Duration.between(activePaso.getInicio(), Instant.now()).toSeconds() / 3600.0;
        }

        // 3. Paso crítico
        boolean pasoCritico = false;
        if (act != null) {
            String actName = act.getNombre() != null ? act.getNombre().toLowerCase() : "";
            List<String> keywords = List.of("aprobacion", "aprobación", "firma", "evaluacion", "evaluación", "decidir", "decision", "decisión", "crítico", "critico");
            if (keywords.stream().anyMatch(actName::contains)) {
                pasoCritico = true;
            }
        }

        // 4 & 5. Docs count and size
        List<Documento> docs = documentoRepository.findByTramiteId(tramiteId);
        int docsCount = docs.size();
        long docsSize = docs.stream().mapToLong(Documento::getTamanioBytes).sum();

        // Call TensorFlow
        IaServiceClient.EnrutamientoResponse aiRes = iaServiceClient.analizarEnrutamientoInteligente(
            cargaRaw,
            horasRaw,
            pasoCritico,
            docsCount,
            docsSize
        );

        // Find candidate for re-routing recommendation
        Usuario mejorCandidato = null;
        if (deptId != null) {
            List<Usuario> candidatos = usuarioRepository.findByDepartamentoIdAndActivoTrue(deptId);
            long minCarga = Long.MAX_VALUE;
            String currentAssigneeId = activePaso != null ? activePaso.getFuncionarioId() : null;

            for (Usuario c : candidatos) {
                if (currentAssigneeId != null && currentAssigneeId.equals(c.getId())) {
                    continue; // Skip current assignee
                }
                long carga = countPendingTasksForUser(c.getId());
                if (carga < minCarga) {
                    minCarga = carga;
                    mejorCandidato = c;
                }
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("tramiteId", tramiteId);
        result.put("politicaNombre", p.getNombre());
        result.put("actividadNombre", act != null ? act.getNombre() : activeStepId);
        result.put("prioridadScore", aiRes.getPrioridadScore());
        result.put("prioridadLabel", aiRes.getPrioridadLabel());
        result.put("riesgoDemora", aiRes.getRiesgoDemora());
        result.put("anomaliaDetectada", aiRes.isAnomaliaDetectada());
        result.put("anomaliaScore", aiRes.getAnomaliaScore());
        result.put("rutaOptimaSugerida", aiRes.getRutaOptimaSugerida());
        
        if (mejorCandidato != null && (cargaRaw > 5 || aiRes.getRiesgoDemora() > 0.5)) {
            result.put("sugerenciaReenrutamiento", "Reasignar tarea a " + mejorCandidato.getNombre() + " (carga actual menor en su departamento)");
            result.put("candidatoReenrutamientoId", mejorCandidato.getId());
        } else {
            result.put("sugerenciaReenrutamiento", null);
            result.put("candidatoReenrutamientoId", null);
        }

        return result;
    }

    public TramiteResponse aplicarReenrutamiento(String tramiteId, String nuevoResponsableId) {
        Tramite t = tramiteRepository.findById(tramiteId)
            .orElseThrow(() -> new ResourceNotFoundException("Trámite no encontrado"));

        if (t.getEstado() != EstadoTramite.EN_PROCESO) {
            throw new BusinessRuleException("El trámite no se encuentra activo");
        }

        String activeStepId = t.getPasoActual().isEmpty() ? null : t.getPasoActual().get(0);
        if (activeStepId == null) {
            throw new BusinessRuleException("El trámite no tiene pasos activos");
        }

        HistorialPaso activePaso = t.getHistorial().stream()
            .filter(h -> h.getActividadId().equals(activeStepId) && h.getFin() == null)
            .findFirst()
            .orElseThrow(() -> new BusinessRuleException("Paso activo no registrado en el historial"));

        Usuario user = usuarioRepository.findById(nuevoResponsableId)
            .orElseThrow(() -> new ResourceNotFoundException("Funcionario sugerido no encontrado"));

        activePaso.setFuncionarioId(user.getId());
        activePaso.setDepartamentoId(user.getDepartamentoId());
        
        Tramite guardado = tramiteRepository.save(t);
        
        Politica p = politicaRepository.findById(t.getPoliticaId())
            .orElseThrow(() -> new ResourceNotFoundException("Política no encontrada"));

        publicarEventosPasos(guardado, p);

        // Fetch client details
        String clienteNombre = null;
        String clienteEmail = null;
        Usuario clienteObj = usuarioRepository.findById(guardado.getClienteId()).orElse(null);
        if (clienteObj != null) {
            clienteNombre = clienteObj.getNombre();
            clienteEmail = clienteObj.getEmail();
        }

        String pasoNombre = getPasoNombre(p, activeStepId);
        String finalLane = getLaneDeActividad(p, activeStepId);
        
        var prio = iaServiceClient.getPrioridad(activePaso.getInicio(), user.getId(), null, pasoNombre, activeStepId);
        
        return TramiteResponse.from(guardado, p.getNombre(), activeStepId, pasoNombre, finalLane, prio.getPrioridad(), prio.getScore(), clienteNombre, clienteEmail);
    }

    private long countPendingTasksForUser(String userId) {
        if (userId == null) return 0;
        return tramiteRepository.findAll().stream()
            .filter(tr -> tr.getEstado() == EstadoTramite.EN_PROCESO)
            .filter(tr -> tr.getHistorial().stream().anyMatch(h -> h.getFin() == null && userId.equals(h.getFuncionarioId())))
            .count();
    }
}

package com.Miproyecto.ZFlow.workflow.application.service;

import com.Miproyecto.ZFlow.shared.model.AccionAuditoria;
import com.Miproyecto.ZFlow.shared.model.TipoEntidadAuditoria;
import com.Miproyecto.ZFlow.shared.service.AuditoriaService;
import com.Miproyecto.ZFlow.workflow.application.dto.ActividadRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.ActualizarPoliticaRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.CrearPoliticaRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.PoliticaResponse;
import com.Miproyecto.ZFlow.workflow.domain.model.Actividad;
import com.Miproyecto.ZFlow.workflow.domain.model.EstadoPolitica;
import com.Miproyecto.ZFlow.workflow.domain.model.EstadoTramite;
import com.Miproyecto.ZFlow.workflow.domain.model.Politica;
import com.Miproyecto.ZFlow.workflow.domain.repository.PoliticaRepository;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Admin-only service for managing policies (workflow designs).
 *
 * <p>Read operations are public to any authenticated user; mutations are
 * admin-only and enforced at the controller via {@code @PreAuthorize}.
 *
 * <p>Enforces RN-06: an ACTIVA policy with open tramites cannot be modified.
 *
 * <p>See: planificacion.md section 7 (Políticas endpoints) and
 * especificacion_bpm.md section 11.3.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PoliticaService {

    private static final List<EstadoTramite> ESTADOS_TRAMITE_ABIERTOS = List.of(
        EstadoTramite.PENDIENTE,
        EstadoTramite.EN_PROCESO,
        EstadoTramite.PAUSADO
    );

    private final PoliticaRepository politicaRepository;
    private final TramiteRepository tramiteRepository;
    private final AuditoriaService auditoriaService;

    // ---- read ------------------------------------------------------------

    public List<PoliticaResponse> list() {
        return politicaRepository.findAll().stream()
            .map(PoliticaResponse::from)
            .toList();
    }

    public List<PoliticaResponse> listByEstado(EstadoPolitica estado) {
        return politicaRepository.findByEstado(estado).stream()
            .map(PoliticaResponse::from)
            .toList();
    }

    public PoliticaResponse findById(String id) {
        return PoliticaResponse.from(getOrThrow(id));
    }

    // ---- write -----------------------------------------------------------

    public PoliticaResponse create(CrearPoliticaRequest req, String creadoPor) {
        String nombre = req.getNombre().trim();
        politicaRepository.findByNombre(nombre).ifPresent(existing -> {
            throw new BusinessRuleException("Policy name already in use: " + nombre);
        });

        Politica p = Politica.builder()
            .nombre(nombre)
            .descripcion(req.getDescripcion())
            .diagramaBpmn(req.getDiagramaBpmn())
            .estado(EstadoPolitica.BORRADOR)
            .creadoPor(creadoPor)
            .actividades(toEntities(req.getActividades(), req.getDiagramaBpmn()))
            .build();

        Politica guardada = politicaRepository.save(p);
        log.info("Created policy id={} nombre={} por={}", guardada.getId(), nombre, creadoPor);
        auditoriaService.registrar(AccionAuditoria.CREAR_POLITICA, TipoEntidadAuditoria.POLITICA, guardada.getId());
        return PoliticaResponse.from(guardada);
    }

    public PoliticaResponse update(String id, ActualizarPoliticaRequest req) {
        Politica p = getOrThrow(id);

        // RN-06: bloquea edición de política ACTIVA con trámites abiertos.
        if (p.getEstado() == EstadoPolitica.ACTIVA) {
            long abiertos = tramiteRepository.countByPoliticaIdAndEstadoIn(id, ESTADOS_TRAMITE_ABIERTOS);
            if (abiertos > 0) {
                throw new BusinessRuleException(
                    "No se puede editar la política '" + p.getNombre() + "' porque tiene "
                    + abiertos + " trámite(s) abierto(s). Desactívala primero."
                );
            }
        }

        if (req.getNombre() != null && !req.getNombre().isBlank()) {
            String nuevoNombre = req.getNombre().trim();
            if (!nuevoNombre.equals(p.getNombre())) {
                politicaRepository.findByNombre(nuevoNombre).ifPresent(other -> {
                    if (!other.getId().equals(id)) {
                        throw new BusinessRuleException("Policy name already in use: " + nuevoNombre);
                    }
                });
                p.setNombre(nuevoNombre);
            }
        }
        if (req.getDescripcion() != null) p.setDescripcion(req.getDescripcion());
        if (req.getDiagramaBpmn() != null) p.setDiagramaBpmn(req.getDiagramaBpmn());
        if (req.getActividades() != null) {
            String bpmn = req.getDiagramaBpmn() != null ? req.getDiagramaBpmn() : p.getDiagramaBpmn();
            p.setActividades(toEntities(req.getActividades(), bpmn));
        }

        Politica guardada = politicaRepository.save(p);
        log.info("Updated policy id={}", id);
        auditoriaService.registrar(AccionAuditoria.MODIFICAR_POLITICA, TipoEntidadAuditoria.POLITICA, guardada.getId());
        return PoliticaResponse.from(guardada);
    }

    public PoliticaResponse cambiarEstado(String id, EstadoPolitica nuevo) {
        Politica p = getOrThrow(id);
        EstadoPolitica actual = p.getEstado();
        if (Objects.equals(actual, nuevo)) {
            return PoliticaResponse.from(p);
        }
        p.setEstado(nuevo);
        Politica guardada = politicaRepository.save(p);
        log.info("Policy id={} estado: {} -> {}", id, actual, nuevo);

        AccionAuditoria accion = (nuevo == EstadoPolitica.ACTIVA) ? AccionAuditoria.ACTIVAR_POLITICA : AccionAuditoria.DESACTIVAR_POLITICA;
        auditoriaService.registrar(accion, TipoEntidadAuditoria.POLITICA, guardada.getId());

        return PoliticaResponse.from(guardada);
    }

    // ---- helpers ---------------------------------------------------------

    private Politica getOrThrow(String id) {
        return politicaRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Policy not found: " + id));
    }

    private List<Actividad> toEntities(List<ActividadRequest> reqs, String xml) {
        if (reqs == null) return List.of();
        return reqs.stream().map(r -> toEntity(r, xml)).collect(Collectors.toList());
    }

    private Actividad toEntity(ActividadRequest r, String xml) {
        String laneName = null;
        if (xml != null && !xml.isBlank()) {
            laneName = BpmnEngine.getLaneForActivity(xml, r.getActividadId());
            if (laneName == null) {
                laneName = r.getLaneName();
            }
        } else {
            laneName = r.getLaneName();
        }

        return Actividad.builder()
            .actividadId(r.getActividadId())
            .nombre(r.getNombre())
            .responsableTipo(r.getResponsableTipo())
            .responsableId(r.getResponsableId())
            .tipoFlujo(r.getTipoFlujo())
            .laneName(laneName)
            .formulario(r.getFormulario())
            .condicionSalida(r.getCondicionSalida())
            .build();
    }
}

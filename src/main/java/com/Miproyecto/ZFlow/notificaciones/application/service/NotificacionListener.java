package com.Miproyecto.ZFlow.notificaciones.application.service;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.notificaciones.domain.model.TipoNotificacion;
import com.Miproyecto.ZFlow.workflow.application.event.WorkflowStepChangedEvent;
import com.Miproyecto.ZFlow.workflow.domain.model.HistorialPaso;
import com.Miproyecto.ZFlow.workflow.domain.model.Tramite;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificacionListener {

    private final NotificacionService notificacionService;
    private final TramiteRepository tramiteRepository;
    private final UsuarioRepository usuarioRepository;

    @EventListener
    public void handleWorkflowStepChanged(WorkflowStepChangedEvent event) {
        log.info("Evento de cambio de paso recibido en el Listener: {}", event);

        String tramiteId = event.getTramiteId();
        String clienteId = event.getClienteId();

        // 1. Trámite Finalizado
        if (event.isEsFinalizado()) {
            notificacionService.crearNotificacion(
                    clienteId,
                    TipoNotificacion.TRAMITE_AVANCE,
                    "Trámite Finalizado",
                    "¡Tu trámite ha finalizado con éxito!",
                    tramiteId
            );
            return;
        }

        // 2. Asignación directa por responsableId
        if (event.getResponsableId() != null && !event.getResponsableId().isBlank()) {
            notificacionService.crearNotificacion(
                    event.getResponsableId(),
                    TipoNotificacion.TAREA_ASIGNADA,
                    "Nueva tarea asignada",
                    "Se te ha asignado una nueva tarea específica en el trámite.",
                    tramiteId
            );
            return;
        }

        String laneName = event.getLaneName();

        // 3. Tarea asignada al Cliente (iniciar o completar datos/documento)
        if ("Cliente".equalsIgnoreCase(laneName)) {
            // Evaluamos si el paso actual requiere subir un archivo para clasificarlo como DOCUMENTO_REQUERIDO
            // Por simplicidad y robustez, mandamos TAREA_ASIGNADA o DOCUMENTO_REQUERIDO
            notificacionService.crearNotificacion(
                    clienteId,
                    TipoNotificacion.TAREA_ASIGNADA,
                    "Acción requerida en tu trámite",
                    "Se requiere que completes información para el avance de tu trámite.",
                    tramiteId
            );
            return;
        }

        // 4. Aprobación del Jefe de departamento del paso anterior
        if ("Jefe".equalsIgnoreCase(laneName)) {
            Tramite tramite = tramiteRepository.findById(tramiteId).orElse(null);
            if (tramite != null) {
                String prevDeptId = null;
                // Buscar el departamento del último paso completado
                for (int i = tramite.getHistorial().size() - 1; i >= 0; i--) {
                    HistorialPaso hp = tramite.getHistorial().get(i);
                    if (hp.getFin() != null && hp.getDepartamentoId() != null) {
                        prevDeptId = hp.getDepartamentoId();
                        break;
                    }
                }

                if (prevDeptId != null) {
                    List<Usuario> jefes = usuarioRepository.findByDepartamentoIdAndActivoTrue(prevDeptId).stream()
                            .filter(u -> u.getRol() == Rol.JEFE)
                            .toList();

                    for (Usuario jefe : jefes) {
                        notificacionService.crearNotificacion(
                                jefe.getId(),
                                TipoNotificacion.TAREA_ASIGNADA,
                                "Aprobación requerida por Jefe",
                                "Se requiere tu revisión y aprobación para el trámite.",
                                tramiteId
                        );
                    }
                } else {
                    log.warn("Se asignó rol Jefe pero no se encontró un paso anterior completado para resolver el departamento en el trámite {}", tramiteId);
                }
            }
            return;
        }

        // 5. Asignación a un departamento (carril por nombre de departamento)
        if (event.getDepartamentoId() != null && !event.getDepartamentoId().isBlank()) {
            List<Usuario> destinatarios = usuarioRepository.findByDepartamentoIdAndActivoTrue(event.getDepartamentoId());
            for (Usuario u : destinatarios) {
                notificacionService.crearNotificacion(
                        u.getId(),
                        TipoNotificacion.TAREA_ASIGNADA,
                        "Nueva tarea disponible",
                        String.format("Hay una nueva tarea disponible para el departamento '%s'.", laneName),
                        tramiteId
                );
            }
        }
    }
}

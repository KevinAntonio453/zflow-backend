package com.Miproyecto.ZFlow.workflow.application.service;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.notificaciones.application.service.NotificacionService;
import com.Miproyecto.ZFlow.notificaciones.domain.model.TipoNotificacion;
import com.Miproyecto.ZFlow.notificaciones.domain.repository.NotificacionRepository;
import com.Miproyecto.ZFlow.workflow.domain.model.EstadoTramite;
import com.Miproyecto.ZFlow.workflow.domain.model.HistorialPaso;
import com.Miproyecto.ZFlow.workflow.domain.model.Tramite;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkflowSchedulerService {

    private final TramiteRepository tramiteRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacionService notificacionService;
    private final NotificacionRepository notificacionRepository;

    /**
     * Checks all EN_PROCESO tramites for SLA violations.
     * Scheduled to run every 10 minutes (600000 ms).
     */
    @Scheduled(fixedDelay = 600000)
    public void verificarVencimientoSla() {
        log.info("Iniciando verificación de vencimiento de SLA de 24 horas");
        try {
            List<Tramite> tramitesActivos = tramiteRepository.findByEstado(EstadoTramite.EN_PROCESO);
            Instant ahora = Instant.now();

            for (Tramite tramite : tramitesActivos) {
                boolean tramiteVencido = false;

                for (HistorialPaso paso : tramite.getHistorial()) {
                    if (paso.getFin() == null && paso.getInicio() != null) {
                        long horasTranscurridas = Duration.between(paso.getInicio(), ahora).toHours();
                        if (horasTranscurridas >= 24) {
                            tramiteVencido = true;
                            break;
                        }
                    }
                }

                if (tramiteVencido) {
                    log.warn("El trámite {} superó las 24 horas en un paso activo. Pausando trámite.", tramite.getId());
                    tramite.setEstado(EstadoTramite.PAUSADO);
                    tramiteRepository.save(tramite);

                    // Notify all administrators
                    List<Usuario> admins = usuarioRepository.findByRol(Rol.ADMIN);
                    String titulo = "Alerta de SLA Excedido";
                    String mensaje = "El trámite con ID " + tramite.getId() + " ha superado el SLA de 24 horas y ha sido PAUSADO.";

                    for (Usuario admin : admins) {
                        boolean yaNotificado = notificacionRepository.existsByTramiteIdAndTipoAndUsuarioId(
                                tramite.getId(),
                                TipoNotificacion.TRAMITE_PAUSADO,
                                admin.getId()
                        );
                        if (!yaNotificado) {
                            notificacionService.crearNotificacion(
                                    admin.getId(),
                                    TipoNotificacion.TRAMITE_PAUSADO,
                                    titulo,
                                    mensaje,
                                    tramite.getId()
                            );
                            log.info("Notificación de SLA excedido creada para el administrador {}", admin.getNombre());
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error durante la verificación de vencimiento de SLA: {}", e.getMessage(), e);
        }
    }
}

package com.Miproyecto.ZFlow.notificaciones.application.service;

import com.Miproyecto.ZFlow.notificaciones.domain.model.Notificacion;
import com.Miproyecto.ZFlow.notificaciones.domain.model.TipoNotificacion;
import com.Miproyecto.ZFlow.notificaciones.domain.repository.NotificacionRepository;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificacionService {

    private final NotificacionRepository notificacionRepository;

    /**
     * Crea y persiste una nueva notificación para un usuario.
     */
    public Notificacion crearNotificacion(String usuarioId, TipoNotificacion tipo, String titulo, String mensaje, String tramiteId) {
        log.info("Creando notificación de tipo {} para usuarioId={}, tramiteId={}", tipo, usuarioId, tramiteId);
        Notificacion notificacion = Notificacion.builder()
                .usuarioId(usuarioId)
                .tipo(tipo)
                .titulo(titulo)
                .mensaje(mensaje)
                .tramiteId(tramiteId)
                .leida(false)
                .createdAt(Instant.now())
                .build();
        return notificacionRepository.save(notificacion);
    }

    /**
     * Obtiene el conteo de notificaciones no leídas para el badge.
     */
    public long obtenerNoLeidasCount(String usuarioId) {
        return notificacionRepository.countByUsuarioIdAndLeidaFalse(usuarioId);
    }

    /**
     * Marca una notificación como leída, validando pertenencia.
     */
    public Notificacion marcarComoLeida(String id, String usuarioId) {
        log.info("Marcando notificación id={} como leída para usuarioId={}", id, usuarioId);
        Notificacion notificacion = notificacionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada: " + id));

        if (!notificacion.getUsuarioId().equals(usuarioId)) {
            throw new BusinessRuleException("No tiene permisos para modificar esta notificación");
        }

        notificacion.setLeida(true);
        return notificacionRepository.save(notificacion);
    }

    /**
     * Marca todas las notificaciones de un usuario como leídas.
     */
    public void marcarTodasComoLeidas(String usuarioId) {
        log.info("Marcando todas las notificaciones como leídas para usuarioId={}", usuarioId);
        List<Notificacion> noLeidas = notificacionRepository.findByUsuarioIdAndLeidaFalseOrderByCreatedAtDesc(usuarioId);
        for (Notificacion n : noLeidas) {
            n.setLeida(true);
        }
        notificacionRepository.saveAll(noLeidas);
    }

    /**
     * Obtiene el historial de notificaciones paginado de un usuario, más recientes primero.
     */
    public Page<Notificacion> obtenerPaginadas(String usuarioId, Pageable pageable) {
        return notificacionRepository.findByUsuarioIdOrderByCreatedAtDesc(usuarioId, pageable);
    }
}

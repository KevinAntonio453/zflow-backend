package com.Miproyecto.ZFlow.notificaciones.domain.repository;

import com.Miproyecto.ZFlow.notificaciones.domain.model.Notificacion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Repository for {@link Notificacion}.
 *
 * <p>See: especificacion_bpm.md section 11.6 and section 19.8 (in-app only
 * for the MVP — WebSocket delivery is wired in a later paso).
 */
public interface NotificacionRepository extends MongoRepository<Notificacion, String> {

    /** Full notification list for a user, newest first. */
    Page<Notificacion> findByUsuarioIdOrderByCreatedAtDesc(String usuarioId, Pageable pageable);

    /** Unread notifications — used for the badge counter and the inbox tab. */
    List<Notificacion> findByUsuarioIdAndLeidaFalseOrderByCreatedAtDesc(String usuarioId);

    /** Count for the unread badge. */
    long countByUsuarioIdAndLeidaFalse(String usuarioId);

    /** Check if notification already exists for SLA. */
    boolean existsByTramiteIdAndTipoAndUsuarioId(String tramiteId, com.Miproyecto.ZFlow.notificaciones.domain.model.TipoNotificacion tipo, String usuarioId);
}

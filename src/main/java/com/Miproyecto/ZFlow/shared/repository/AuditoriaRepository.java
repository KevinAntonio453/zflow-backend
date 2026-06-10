package com.Miproyecto.ZFlow.shared.repository;

import com.Miproyecto.ZFlow.shared.model.AccionAuditoria;
import com.Miproyecto.ZFlow.shared.model.Auditoria;
import com.Miproyecto.ZFlow.shared.model.TipoEntidadAuditoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

/**
 * Cross-cutting repository for the {@code auditoria} collection.
 *
 * <p>See: especificacion_bpm.md section 19.6 and RNF-06.
 *
 * <p>Lives in the shared kernel because every bounded context writes here.
 */
public interface AuditoriaRepository extends MongoRepository<Auditoria, String> {

    /** Activity feed for a given user, newest first. */
    List<Auditoria> findByUsuarioIdOrderByCreatedAtDesc(String usuarioId);

    /** History of changes for a specific entity (e.g. "who modified this policy"). */
    List<Auditoria> findByEntidadIdAndEntidadTipoOrderByCreatedAtDesc(
        String entidadId, TipoEntidadAuditoria entidadTipo);

    /** Filter by action over a time range (for reports). */
    Page<Auditoria> findByAccionAndCreatedAtBetween(
        AccionAuditoria accion, Instant desde, Instant hasta, Pageable pageable);

    /** Generic time-range query, paginated. */
    Page<Auditoria> findByCreatedAtBetween(
        Instant desde, Instant hasta, Pageable pageable);
}

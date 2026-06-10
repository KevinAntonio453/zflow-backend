package com.Miproyecto.ZFlow.documental.domain.repository;

import com.Miproyecto.ZFlow.documental.domain.model.Documento;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Documento}.
 *
 * <p>See: especificacion_bpm.md section 11.5.
 */
public interface DocumentoRepository extends MongoRepository<Documento, String> {

    /** Documents attached to a tramite (for the tramite detail page). */
    List<Documento> findByTramiteId(String tramiteId);

    /** Lookup by S3 key (for sync / cleanup of orphaned objects). */
    Optional<Documento> findByS3Key(String s3Key);

    /** Documents the user is granted access to via the {@code permisos} array. */
    List<Documento> findByPermisosContaining(String usuarioId);
}

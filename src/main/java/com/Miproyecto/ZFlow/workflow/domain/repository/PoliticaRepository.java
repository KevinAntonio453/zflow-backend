package com.Miproyecto.ZFlow.workflow.domain.repository;

import com.Miproyecto.ZFlow.workflow.domain.model.EstadoPolitica;
import com.Miproyecto.ZFlow.workflow.domain.model.Politica;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Politica}.
 *
 * <p>See: especificacion_bpm.md section 11.3.
 */
public interface PoliticaRepository extends MongoRepository<Politica, String> {

    /** Filter by lifecycle state (admin panel: "show me only ACTIVA"). */
    List<Politica> findByEstado(EstadoPolitica estado);

    /** Lookup by name (uniqueness check / search). */
    Optional<Politica> findByNombre(String nombre);
}

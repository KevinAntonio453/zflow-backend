package com.Miproyecto.ZFlow.auth.domain.repository;

import com.Miproyecto.ZFlow.auth.domain.model.Departamento;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Departamento}.
 *
 * <p>See: especificacion_bpm.md section 11.2.
 */
public interface DepartamentoRepository extends MongoRepository<Departamento, String> {

    /** Lookup by name (used by admin to avoid duplicates). */
    Optional<Departamento> findByNombre(String nombre);

    /** Dropdown of active departments. */
    List<Departamento> findByActivoTrue();
}

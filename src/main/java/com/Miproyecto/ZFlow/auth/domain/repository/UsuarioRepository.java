package com.Miproyecto.ZFlow.auth.domain.repository;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Usuario}.
 *
 * <p>See: especificacion_bpm.md section 11.1.
 */
public interface UsuarioRepository extends MongoRepository<Usuario, String> {

    /** Used by the auth service for login and for uniqueness checks at registration. */
    Optional<Usuario> findByEmail(String email);

    /** True if a user with this email already exists. */
    boolean existsByEmail(String email);

    /** Users holding a given role. Used by the admin panel to list admins / funcionarios, etc. */
    List<Usuario> findByRol(Rol rol);

    /** Active members of a department, used by the workflow router to pick a responsible. */
    List<Usuario> findByDepartamentoIdAndActivoTrue(String departamentoId);

    /** Count of users assigned to a department. Used to block department deletion. */
    long countByDepartamentoId(String departamentoId);
}

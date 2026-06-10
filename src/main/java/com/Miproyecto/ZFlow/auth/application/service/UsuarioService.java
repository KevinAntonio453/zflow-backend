package com.Miproyecto.ZFlow.auth.application.service;

import com.Miproyecto.ZFlow.auth.application.dto.ChangeEstadoRequest;
import com.Miproyecto.ZFlow.auth.application.dto.CreateUsuarioRequest;
import com.Miproyecto.ZFlow.auth.application.dto.UpdateUsuarioRequest;
import com.Miproyecto.ZFlow.auth.application.dto.UsuarioAdminResponse;
import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.DepartamentoRepository;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import com.Miproyecto.ZFlow.shared.exception.EmailAlreadyExistsException;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Admin-only service for managing users.
 *
 * <p>Public self-registration (always yields {@link Rol#CLIENTE}) goes
 * through {@code AuthService.register} instead. All endpoints here are
 * restricted to administrators via {@code @PreAuthorize} on the controller.
 *
 * <p>See: planificacion.md section 6 (Usuarios endpoints), section 8
 * (Roles y permisos), and section 13 (Módulo 3: CRUD completo).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final DepartamentoRepository departamentoRepository;
    private final PasswordEncoder passwordEncoder;

    // ---- read -----------------------------------------------------------

    public List<UsuarioAdminResponse> list() {
        return usuarioRepository.findAll().stream()
            .map(UsuarioAdminResponse::from)
            .toList();
    }

    public UsuarioAdminResponse findById(String id) {
        return UsuarioAdminResponse.from(getOrThrow(id));
    }

    // ---- write ----------------------------------------------------------

    public UsuarioAdminResponse create(CreateUsuarioRequest req, String currentUserId) {
        String email = req.getEmail().trim().toLowerCase();
        if (usuarioRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException("Email already registered: " + email);
        }
        validateDepartamento(req.getRol(), req.getDepartamentoId());

        Usuario nuevo = Usuario.builder()
            .nombre(req.getNombre().trim())
            .email(email)
            .passwordHash(passwordEncoder.encode(req.getPassword()))
            .rol(req.getRol())
            .departamentoId(req.getDepartamentoId())
            .activo(true)
            .build();
        Usuario guardado = usuarioRepository.save(nuevo);
        log.info("Admin {} created user id={} email={} rol={}",
            currentUserId, guardado.getId(), email, guardado.getRol());
        return UsuarioAdminResponse.from(guardado);
    }

    public UsuarioAdminResponse update(String id, UpdateUsuarioRequest req, String currentUserId) {
        Usuario u = getOrThrow(id);
        if (req.getEmail() != null && !req.getEmail().isBlank()) {
            String nuevoEmail = req.getEmail().trim().toLowerCase();
            if (!nuevoEmail.equals(u.getEmail())) {
                usuarioRepository.findByEmail(nuevoEmail).ifPresent(other -> {
                    if (!other.getId().equals(id)) {
                        throw new EmailAlreadyExistsException("Email already in use: " + nuevoEmail);
                    }
                });
                u.setEmail(nuevoEmail);
            }
        }
        if (req.getNombre() != null && !req.getNombre().isBlank()) {
            u.setNombre(req.getNombre().trim());
        }
        if (req.getRol() != null) {
            validateDepartamento(req.getRol(), req.getDepartamentoId() != null ? req.getDepartamentoId() : u.getDepartamentoId());
            u.setRol(req.getRol());
        }
        if (req.getDepartamentoId() != null) {
            validateDepartamento(u.getRol(), req.getDepartamentoId());
            u.setDepartamentoId(req.getDepartamentoId());
        }
        if (req.getActivo() != null) {
            u.setActivo(req.getActivo());
        }
        Usuario guardado = usuarioRepository.save(u);
        log.info("Admin {} updated user id={}", currentUserId, id);
        return UsuarioAdminResponse.from(guardado);
    }

    public UsuarioAdminResponse changeEstado(String id, ChangeEstadoRequest req, String currentUserId) {
        Usuario u = getOrThrow(id);
        boolean nuevoEstado = Boolean.TRUE.equals(req.getActivo());
        if (!nuevoEstado && Boolean.TRUE.equals(u.getActivo()) && u.getRol() == Rol.ADMIN) {
            ensureNotLastAdmin();
        }
        u.setActivo(nuevoEstado);
        Usuario guardado = usuarioRepository.save(u);
        log.info("Admin {} set user id={} activo={}", currentUserId, id, nuevoEstado);
        return UsuarioAdminResponse.from(guardado);
    }

    public void delete(String id, String currentUserId) {
        Usuario u = getOrThrow(id);
        if (id.equals(currentUserId)) {
            throw new BusinessRuleException("Cannot delete your own user account");
        }
        if (u.getRol() == Rol.ADMIN) {
            ensureNotLastAdmin();
        }
        usuarioRepository.delete(u);
        log.info("Admin {} deleted user id={} email={}", currentUserId, id, u.getEmail());
    }

    // ---- helpers --------------------------------------------------------

    private Usuario getOrThrow(String id) {
        return usuarioRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    private void validateDepartamento(Rol rol, String departamentoId) {
        boolean required = (rol == Rol.JEFE || rol == Rol.FUNCIONARIO);
        if (required && (departamentoId == null || departamentoId.isBlank())) {
            throw new BusinessRuleException(
                "Department is required for role " + rol);
        }
        if (departamentoId != null && !departamentoId.isBlank()
            && !departamentoRepository.existsById(departamentoId)) {
            throw new ResourceNotFoundException("Department not found: " + departamentoId);
        }
    }

    /**
     * Guard against disabling or deleting the only remaining active admin,
     * which would lock the system out of all admin endpoints.
     */
    private void ensureNotLastAdmin() {
        long activeAdmins = usuarioRepository.findByRol(Rol.ADMIN).stream()
            .filter(u -> Boolean.TRUE.equals(u.getActivo()))
            .count();
        if (activeAdmins <= 1) {
            throw new BusinessRuleException(
                "Cannot disable or delete the last active admin user");
        }
    }
}

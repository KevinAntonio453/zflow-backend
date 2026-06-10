package com.Miproyecto.ZFlow.auth.application.service;

import com.Miproyecto.ZFlow.auth.application.dto.AuthResponse;
import com.Miproyecto.ZFlow.auth.application.dto.LoginRequest;
import com.Miproyecto.ZFlow.auth.application.dto.RefreshRequest;
import com.Miproyecto.ZFlow.auth.application.dto.RegisterRequest;
import com.Miproyecto.ZFlow.auth.application.dto.UserResponse;
import com.Miproyecto.ZFlow.auth.application.dto.UpdateProfileRequest;
import com.Miproyecto.ZFlow.auth.application.dto.ChangePasswordRequest;
import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import com.Miproyecto.ZFlow.shared.exception.EmailAlreadyExistsException;
import com.Miproyecto.ZFlow.shared.exception.InvalidCredentialsException;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import com.Miproyecto.ZFlow.shared.util.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Application service for authentication: register, login, refresh, me.
 *
 * <p>For the MVP, registration always creates a {@link Rol#CLIENTE} user.
 * Other roles (admin, jefe, funcionario) are created by the admin via the
 * user-management module in a later paso.
 *
 * <p>Refresh tokens are stateless (signed JWT, no DB record). This is a
 * known simplification documented in the plan — for production a server-
 * side revocation list would be added.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    // ---- register -------------------------------------------------------

    public AuthResponse register(RegisterRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        if (usuarioRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException("Email already registered: " + email);
        }
        Usuario nuevo = Usuario.builder()
            .nombre(req.getNombre().trim())
            .email(email)
            .passwordHash(passwordEncoder.encode(req.getPassword()))
            .rol(Rol.CLIENTE)
            .activo(true)
            .build();
        Usuario guardado = usuarioRepository.save(nuevo);
        log.info("Registered new user: id={}, email={}", guardado.getId(), email);
        return buildAuthResponse(guardado);
    }

    // ---- login ----------------------------------------------------------

    public AuthResponse login(LoginRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        Usuario u = usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));
        if (!Boolean.TRUE.equals(u.getActivo())) {
            throw new InvalidCredentialsException("Account disabled");
        }
        if (!passwordEncoder.matches(req.getPassword(), u.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }
        log.info("Login ok: id={}, email={}", u.getId(), email);
        return buildAuthResponse(u);
    }

    // ---- refresh --------------------------------------------------------

    public AuthResponse refresh(RefreshRequest req) {
        Claims claims;
        try {
            claims = jwtUtil.parseAndValidate(req.getRefreshToken(), "refresh");
        } catch (JwtException ex) {
            throw new InvalidCredentialsException("Invalid or expired refresh token");
        }
        String userId = claims.getSubject();
        Usuario u = usuarioRepository.findById(userId)
            .orElseThrow(() -> new InvalidCredentialsException("User no longer exists"));
        if (!Boolean.TRUE.equals(u.getActivo())) {
            throw new InvalidCredentialsException("Account disabled");
        }
        return buildAuthResponse(u);
    }

    // ---- me -------------------------------------------------------------

    public UserResponse me(String userId) {
        Usuario u = usuarioRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        return toUserResponse(u);
    }

    // ---- helpers --------------------------------------------------------

    private AuthResponse buildAuthResponse(Usuario u) {
        String access = jwtUtil.generateAccessToken(u.getId(), u.getEmail(), u.getRol());
        String refresh = jwtUtil.generateRefreshToken(u.getId());
        return AuthResponse.builder()
            .accessToken(access)
            .refreshToken(refresh)
            .tokenType("Bearer")
            .expiresIn(jwtUtil.getAccessTtlSeconds())
            .user(toUserResponse(u))
            .build();
    }

    private UserResponse toUserResponse(Usuario u) {
        return UserResponse.builder()
            .id(u.getId())
            .nombre(u.getNombre())
            .email(u.getEmail())
            .rol(u.getRol())
            .departamentoId(u.getDepartamentoId())
            .activo(u.getActivo())
            .build();
    }

    public UserResponse updateProfile(String userId, UpdateProfileRequest req) {
        Usuario u = usuarioRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        String nuevoEmail = req.getEmail().trim().toLowerCase();
        if (!nuevoEmail.equals(u.getEmail())) {
            usuarioRepository.findByEmail(nuevoEmail).ifPresent(other -> {
                if (!other.getId().equals(userId)) {
                    throw new EmailAlreadyExistsException("Email already in use: " + nuevoEmail);
                }
            });
            u.setEmail(nuevoEmail);
        }
        u.setNombre(req.getNombre().trim());
        Usuario guardado = usuarioRepository.save(u);
        log.info("User id={} updated their profile: email={}, nombre={}", userId, nuevoEmail, u.getNombre());
        return toUserResponse(guardado);
    }

    public void changePassword(String userId, ChangePasswordRequest req) {
        Usuario u = usuarioRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        if (!passwordEncoder.matches(req.getOldPassword(), u.getPasswordHash())) {
            throw new BusinessRuleException("La contraseña actual es incorrecta");
        }

        u.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        usuarioRepository.save(u);
        log.info("User id={} successfully changed their password", userId);
    }
}

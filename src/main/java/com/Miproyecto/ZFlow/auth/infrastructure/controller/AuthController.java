package com.Miproyecto.ZFlow.auth.infrastructure.controller;

import com.Miproyecto.ZFlow.auth.application.dto.AuthResponse;
import com.Miproyecto.ZFlow.auth.application.dto.LoginRequest;
import com.Miproyecto.ZFlow.auth.application.dto.RefreshRequest;
import com.Miproyecto.ZFlow.auth.application.dto.RegisterRequest;
import com.Miproyecto.ZFlow.auth.application.dto.UserResponse;
import com.Miproyecto.ZFlow.auth.application.dto.UpdateProfileRequest;
import com.Miproyecto.ZFlow.auth.application.dto.ChangePasswordRequest;
import com.Miproyecto.ZFlow.auth.application.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for authentication endpoints.
 *
 * <p>All routes are public except {@code /me}, which requires a valid
 * JWT (enforced by {@code SecurityConfig}).
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** Anyone can register; new users always get the {@code CLIENTE} role. */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(req));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.login(req));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest req) {
        return ResponseEntity.ok(authService.refresh(req));
    }

    /**
     * Returns the currently authenticated user. Requires a valid JWT
     * (the {@code JwtAuthenticationFilter} puts the userId in the
     * authentication principal).
     */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(Authentication authentication) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(authService.me(userId));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateProfile(
            Authentication authentication,
            @Valid @RequestBody UpdateProfileRequest req
    ) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(authService.updateProfile(userId, req));
    }

    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest req
    ) {
        String userId = (String) authentication.getPrincipal();
        authService.changePassword(userId, req);
        return ResponseEntity.noContent().build();
    }

    /**
     * Stateless logout — the server doesn't keep session state, so logout
     * is purely a client-side concern (delete the tokens). Returns 204.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }
}

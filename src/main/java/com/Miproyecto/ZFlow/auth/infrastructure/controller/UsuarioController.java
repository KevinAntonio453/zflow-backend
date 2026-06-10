package com.Miproyecto.ZFlow.auth.infrastructure.controller;

import com.Miproyecto.ZFlow.auth.application.dto.ChangeEstadoRequest;
import com.Miproyecto.ZFlow.auth.application.dto.CreateUsuarioRequest;
import com.Miproyecto.ZFlow.auth.application.dto.UpdateUsuarioRequest;
import com.Miproyecto.ZFlow.auth.application.dto.UsuarioAdminResponse;
import com.Miproyecto.ZFlow.auth.application.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for admin-managed user CRUD.
 *
 * <p>Public self-registration is exposed at
 * {@code POST /api/v1/auth/register} (handled by {@code AuthController}).
 * All endpoints here are restricted to administrators via
 * {@code @PreAuthorize}.
 */
@RestController
@RequestMapping("/api/v1/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UsuarioAdminResponse>> list() {
        return ResponseEntity.ok(usuarioService.list());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UsuarioAdminResponse> findById(@PathVariable String id) {
        return ResponseEntity.ok(usuarioService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UsuarioAdminResponse> create(
        @Valid @RequestBody CreateUsuarioRequest req,
        Authentication authentication
    ) {
        String currentUserId = (String) authentication.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(usuarioService.create(req, currentUserId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UsuarioAdminResponse> update(
        @PathVariable String id,
        @Valid @RequestBody UpdateUsuarioRequest req,
        Authentication authentication
    ) {
        String currentUserId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(usuarioService.update(id, req, currentUserId));
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UsuarioAdminResponse> changeEstado(
        @PathVariable String id,
        @Valid @RequestBody ChangeEstadoRequest req,
        Authentication authentication
    ) {
        String currentUserId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(usuarioService.changeEstado(id, req, currentUserId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(
        @PathVariable String id,
        Authentication authentication
    ) {
        String currentUserId = (String) authentication.getPrincipal();
        usuarioService.delete(id, currentUserId);
        return ResponseEntity.noContent().build();
    }
}

package com.Miproyecto.ZFlow.auth.infrastructure.controller;

import com.Miproyecto.ZFlow.auth.application.dto.CreateDepartamentoRequest;
import com.Miproyecto.ZFlow.auth.application.dto.DepartamentoResponse;
import com.Miproyecto.ZFlow.auth.application.dto.UpdateDepartamentoRequest;
import com.Miproyecto.ZFlow.auth.application.service.DepartamentoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for department management.
 *
 * <p>Read endpoints ({@code GET}) are open to any authenticated user.
 * Write endpoints ({@code POST}, {@code PUT}, {@code DELETE}) are
 * restricted to administrators only — enforced via {@code @PreAuthorize}
 * which requires {@code @EnableMethodSecurity} in the security config.
 */
@RestController
@RequestMapping("/api/v1/departamentos")
@RequiredArgsConstructor
public class DepartamentoController {

    private final DepartamentoService departamentoService;

    @GetMapping
    public ResponseEntity<List<DepartamentoResponse>> list() {
        return ResponseEntity.ok(departamentoService.list());
    }

    @GetMapping("/{id}")
    public ResponseEntity<DepartamentoResponse> findById(@PathVariable String id) {
        return ResponseEntity.ok(departamentoService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DepartamentoResponse> create(@Valid @RequestBody CreateDepartamentoRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(departamentoService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DepartamentoResponse> update(
        @PathVariable String id, @Valid @RequestBody UpdateDepartamentoRequest req
    ) {
        return ResponseEntity.ok(departamentoService.update(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        departamentoService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

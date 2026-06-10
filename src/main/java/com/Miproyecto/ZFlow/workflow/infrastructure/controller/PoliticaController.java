package com.Miproyecto.ZFlow.workflow.infrastructure.controller;

import com.Miproyecto.ZFlow.workflow.application.dto.ActualizarPoliticaRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.CrearPoliticaRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.PoliticaResponse;
import com.Miproyecto.ZFlow.workflow.application.service.PoliticaService;
import com.Miproyecto.ZFlow.workflow.domain.model.EstadoPolitica;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for policy (workflow design) management.
 *
 * <p>Read endpoints ({@code GET}) are open to any authenticated user.
 * Write endpoints ({@code POST}, {@code PUT}, {@code PATCH}) are restricted
 * to administrators only — enforced via {@code @PreAuthorize} which
 * requires {@code @EnableMethodSecurity} in the security config.
 *
 * <p>See: planificacion.md section 7 (Políticas endpoints) and
 * especificacion_bpm.md section 11.3.
 */
@RestController
@RequestMapping("/api/v1/politicas")
@RequiredArgsConstructor
public class PoliticaController {

    private final PoliticaService politicaService;

    // ---- read ------------------------------------------------------------

    @GetMapping
    public ResponseEntity<List<PoliticaResponse>> list(
        @RequestParam(value = "estado", required = false) EstadoPolitica estado
    ) {
        List<PoliticaResponse> result = (estado == null)
            ? politicaService.list()
            : politicaService.listByEstado(estado);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PoliticaResponse> findById(@PathVariable String id) {
        return ResponseEntity.ok(politicaService.findById(id));
    }

    // ---- write -----------------------------------------------------------

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PoliticaResponse> create(
        @Valid @RequestBody CrearPoliticaRequest req,
        Authentication authentication
    ) {
        // Per the JwtAuthenticationFilter, the principal is the userId (String).
        String creadoPor = authentication != null ? (String) authentication.getPrincipal() : "system";
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(politicaService.create(req, creadoPor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PoliticaResponse> update(
        @PathVariable String id,
        @Valid @RequestBody ActualizarPoliticaRequest req
    ) {
        return ResponseEntity.ok(politicaService.update(id, req));
    }

    @PatchMapping("/{id}/activar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PoliticaResponse> activate(@PathVariable String id) {
        return ResponseEntity.ok(politicaService.cambiarEstado(id, EstadoPolitica.ACTIVA));
    }

    @PatchMapping("/{id}/desactivar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PoliticaResponse> deactivate(@PathVariable String id) {
        return ResponseEntity.ok(politicaService.cambiarEstado(id, EstadoPolitica.INACTIVA));
    }
}

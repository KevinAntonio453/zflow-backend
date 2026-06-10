package com.Miproyecto.ZFlow.workflow.infrastructure.controller;

import com.Miproyecto.ZFlow.workflow.application.dto.CompletarPasoRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.CreateTramiteRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.TramiteResponse;
import com.Miproyecto.ZFlow.workflow.application.service.TramiteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tramites")
@RequiredArgsConstructor
public class TramiteController {

    private final TramiteService tramiteService;

    @PostMapping
    public ResponseEntity<TramiteResponse> create(
        @Valid @RequestBody CreateTramiteRequest req,
        Authentication auth
    ) {
        String userId = (String) auth.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(tramiteService.instanciar(req, userId));
    }

    @GetMapping
    public ResponseEntity<List<TramiteResponse>> list(Authentication auth) {
        String userId = (String) auth.getPrincipal();
        boolean isAdmin = auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean isClient = auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_CLIENTE"));

        return ResponseEntity.ok(tramiteService.listForUser(userId, isAdmin, isClient));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TramiteResponse> findById(@PathVariable String id) {
        return ResponseEntity.ok(tramiteService.getById(id));
    }

    @PostMapping("/{id}/completar")
    public ResponseEntity<TramiteResponse> completarPaso(
        @PathVariable String id,
        @Valid @RequestBody CompletarPasoRequest req,
        Authentication auth
    ) {
        String userId = (String) auth.getPrincipal();
        return ResponseEntity.ok(tramiteService.completarPaso(id, req, userId));
    }

    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable String id, Authentication auth) {
        String userId = (String) auth.getPrincipal();
        tramiteService.cancelar(id, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sugerir-politica")
    @PreAuthorize("hasRole('CLIENTE')")
    public ResponseEntity<com.Miproyecto.ZFlow.workflow.infrastructure.client.IaServiceClient.SugerenciaPoliticaResponse> sugerirPolitica(
        @RequestParam("file") MultipartFile file
    ) throws IOException {
        var response = tramiteService.sugerirPolitica(file.getBytes(), file.getContentType());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/transcribir")
    public ResponseEntity<java.util.Map<String, String>> transcribir(
        @RequestParam("file") MultipartFile file
    ) throws IOException {
        String text = tramiteService.transcribir(file.getBytes(), file.getContentType());
        return ResponseEntity.ok(java.util.Map.of("text", text));
    }

    @GetMapping("/{id}/diagnostico-ia")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<java.util.Map<String, Object>> obtenerDiagnosticoIa(@PathVariable String id) {
        return ResponseEntity.ok(tramiteService.obtenerDiagnosticoIa(id));
    }

    @PatchMapping("/{id}/reenrutar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TramiteResponse> aplicarReenrutamiento(
        @PathVariable String id,
        @RequestParam("nuevoResponsableId") String nuevoResponsableId
    ) {
        return ResponseEntity.ok(tramiteService.aplicarReenrutamiento(id, nuevoResponsableId));
    }
}

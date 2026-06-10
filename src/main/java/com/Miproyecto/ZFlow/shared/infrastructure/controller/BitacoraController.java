package com.Miproyecto.ZFlow.shared.infrastructure.controller;

import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.documental.domain.model.Documento;
import com.Miproyecto.ZFlow.documental.domain.repository.DocumentoRepository;
import com.Miproyecto.ZFlow.shared.application.dto.BitacoraResponse;
import com.Miproyecto.ZFlow.shared.model.Auditoria;
import com.Miproyecto.ZFlow.shared.repository.AuditoriaRepository;
import com.Miproyecto.ZFlow.workflow.domain.model.Politica;
import com.Miproyecto.ZFlow.workflow.domain.model.Tramite;
import com.Miproyecto.ZFlow.workflow.domain.repository.PoliticaRepository;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bitacora")
@RequiredArgsConstructor
@Slf4j
public class BitacoraController {

    private final AuditoriaRepository auditoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PoliticaRepository politicaRepository;
    private final DocumentoRepository documentoRepository;
    private final TramiteRepository tramiteRepository;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<BitacoraResponse>> list(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        log.info("Request para obtener bitácora de auditoría paginada y traducida");
        Pageable sortedPageable = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<Auditoria> page = auditoriaRepository.findAll(sortedPageable);
        
        Page<BitacoraResponse> responsePage = page.map(this::mapToResponse);
        return ResponseEntity.ok(responsePage);
    }

    private BitacoraResponse mapToResponse(Auditoria audit) {
        String userNombre = "Sistema ZFlow";
        String userEmail = "system@zflow.com";

        if (audit.getUsuarioId() != null && !audit.getUsuarioId().equalsIgnoreCase("SYSTEM")) {
            Usuario u = usuarioRepository.findById(audit.getUsuarioId()).orElse(null);
            if (u != null) {
                userNombre = u.getNombre();
                userEmail = u.getEmail();
            } else {
                userNombre = "Usuario (" + audit.getUsuarioId() + ")";
                userEmail = "desconocido";
            }
        }

        String entidadNombre = audit.getEntidadId();
        if (audit.getEntidadTipo() != null && audit.getEntidadId() != null) {
            switch (audit.getEntidadTipo()) {
                case POLITICA:
                    Politica p = politicaRepository.findById(audit.getEntidadId()).orElse(null);
                    if (p != null) {
                        entidadNombre = p.getNombre();
                    }
                    break;
                case DOCUMENTO:
                    Documento d = documentoRepository.findById(audit.getEntidadId()).orElse(null);
                    if (d != null) {
                        entidadNombre = d.getNombre();
                    }
                    break;
                case USUARIO:
                    Usuario uEnt = usuarioRepository.findById(audit.getEntidadId()).orElse(null);
                    if (uEnt != null) {
                        entidadNombre = uEnt.getNombre();
                    }
                    break;
                case TRAMITE:
                    Tramite t = tramiteRepository.findById(audit.getEntidadId()).orElse(null);
                    if (t != null) {
                        Politica pt = politicaRepository.findById(t.getPoliticaId()).orElse(null);
                        if (pt != null) {
                            entidadNombre = "Trámite: " + pt.getNombre();
                        } else {
                            entidadNombre = "Trámite ID: " + t.getId();
                        }
                    }
                    break;
            }
        }

        return BitacoraResponse.builder()
                .id(audit.getId())
                .usuarioNombre(userNombre)
                .usuarioEmail(userEmail)
                .accion(audit.getAccion() != null ? audit.getAccion().name() : "DESCONOCIDA")
                .entidadTipo(audit.getEntidadTipo() != null ? audit.getEntidadTipo().name() : "DESCONOCIDA")
                .entidadNombre(entidadNombre)
                .detalle(audit.getDetalle())
                .createdAt(audit.getCreatedAt())
                .build();
    }
}

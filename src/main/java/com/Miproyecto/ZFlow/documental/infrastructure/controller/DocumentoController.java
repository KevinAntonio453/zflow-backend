package com.Miproyecto.ZFlow.documental.infrastructure.controller;

import com.Miproyecto.ZFlow.documental.application.service.DocumentoService;
import com.Miproyecto.ZFlow.documental.domain.model.Documento;
import com.Miproyecto.ZFlow.documental.domain.model.VersionDocumento;
import com.Miproyecto.ZFlow.shared.model.AccionAuditoria;
import com.Miproyecto.ZFlow.shared.model.TipoEntidadAuditoria;
import com.Miproyecto.ZFlow.shared.service.AuditoriaService;
import com.Miproyecto.ZFlow.workflow.application.service.TramiteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/documentos")
@RequiredArgsConstructor
@Slf4j
public class DocumentoController {

    private final DocumentoService documentoService;
    private final TramiteService tramiteService;
    private final AuditoriaService auditoriaService;

    @PostMapping("/upload")
    public ResponseEntity<Documento> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("tramiteId") String tramiteId,
            Authentication auth
    ) throws IOException {
        String userId = (String) auth.getPrincipal();
        log.info("Request para subir documento nuevo en tramiteId={} por usuario={}", tramiteId, userId);
        Documento doc = documentoService.subirDocumento(
                tramiteId,
                file.getOriginalFilename(),
                file.getContentType(),
                file.getBytes(),
                userId
        );
        auditoriaService.registrar(AccionAuditoria.SUBIR_DOCUMENTO, TipoEntidadAuditoria.DOCUMENTO, doc.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(doc);
    }

    @GetMapping("/tramite/{tramiteId}")
    public ResponseEntity<List<Documento>> listByTramite(@PathVariable String tramiteId) {
        log.info("Request para listar documentos del tramiteId={}", tramiteId);
        return ResponseEntity.ok(documentoService.obtenerPorTramiteId(tramiteId));
    }

    @GetMapping("/{id}/descargar")
    public ResponseEntity<byte[]> descargar(@PathVariable String id) {
        log.info("Request para descargar documento id={}", id);
        Documento doc = documentoService.obtenerPorId(id);
        byte[] data = documentoService.descargarBytes(doc.getS3Key());

        String filename = doc.getNombre() != null ? doc.getNombre() : "documento";
        String mime = doc.getTipoMime() != null ? doc.getTipoMime() : "application/octet-stream";

        auditoriaService.registrar(AccionAuditoria.VER_DOCUMENTO, TipoEntidadAuditoria.DOCUMENTO, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mime))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(data);
    }

    @GetMapping("/{id}/versiones")
    public ResponseEntity<List<VersionDocumento>> listVersiones(@PathVariable String id) {
        log.info("Request para listar versiones históricas del documento id={}", id);
        Documento doc = documentoService.obtenerPorId(id);
        return ResponseEntity.ok(doc.getVersiones());
    }

    @PostMapping("/{id}/nueva-version")
    public ResponseEntity<Documento> nuevaVersion(
            @PathVariable String id,
            @RequestParam("file") MultipartFile file,
            Authentication auth
    ) throws IOException {
        String userId = (String) auth.getPrincipal();
        log.info("Request para subir nueva versión del documento id={} por usuario={}", id, userId);
        Documento doc = documentoService.subirNuevaVersion(
                id,
                file.getContentType(),
                file.getBytes(),
                userId
        );
        auditoriaService.registrar(AccionAuditoria.MODIFICAR_DOCUMENTO, TipoEntidadAuditoria.DOCUMENTO, doc.getId());
        return ResponseEntity.ok(doc);
    }

    @PutMapping("/{id}/restaurar/{version}")
    public ResponseEntity<Documento> restaurar(
            @PathVariable String id,
            @PathVariable Integer version
    ) {
        log.info("Request para restaurar versión {} del documento id={}", version, id);
        Documento doc = documentoService.restaurarVersion(id, version);
        auditoriaService.registrar(AccionAuditoria.MODIFICAR_DOCUMENTO, TipoEntidadAuditoria.DOCUMENTO, doc.getId());
        return ResponseEntity.ok(doc);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable String id) {
        log.info("Request para eliminar documento id={}", id);
        documentoService.eliminarDocumento(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/analizar")
    public ResponseEntity<Documento> analizar(@PathVariable String id) {
        log.info("Request para analizar con IA el documento id={}", id);
        Documento doc = documentoService.obtenerPorId(id);
        String datosFormularioJson = tramiteService.obtenerDatosFormularioConsolidadosJson(doc.getTramiteId());
        Documento analizado = documentoService.analizarDocumentoConIa(id, datosFormularioJson);
        return ResponseEntity.ok(analizado);
    }
}

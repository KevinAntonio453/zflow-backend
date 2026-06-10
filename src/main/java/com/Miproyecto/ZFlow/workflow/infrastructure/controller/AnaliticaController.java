package com.Miproyecto.ZFlow.workflow.infrastructure.controller;

import com.Miproyecto.ZFlow.workflow.application.service.AnaliticaService;
import com.Miproyecto.ZFlow.workflow.application.service.TramiteService;
import com.Miproyecto.ZFlow.workflow.application.dto.TramiteResponse;
import com.Miproyecto.ZFlow.workflow.infrastructure.client.IaServiceClient;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/v1/analitica")
@RequiredArgsConstructor
public class AnaliticaController {

    private final AnaliticaService analiticaService;
    private final IaServiceClient iaServiceClient;
    private final TramiteService tramiteService;

    @GetMapping("/admin-dashboard/metricas")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AnaliticaService.AdminMetricasResponse> getAdminMetricas() {
        return ResponseEntity.ok(analiticaService.getAdminMetricas());
    }

    @GetMapping("/admin-dashboard/graficas")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AnaliticaService.AdminGraficasResponse> getAdminGraficas() {
        return ResponseEntity.ok(analiticaService.getAdminGraficas());
    }

    @GetMapping("/jefe-dashboard/metricas")
    @PreAuthorize("hasRole('JEFE')")
    public ResponseEntity<AnaliticaService.JefeMetricasResponse> getJefeMetricas(Authentication auth) {
        String jefeId = (String) auth.getPrincipal();
        return ResponseEntity.ok(analiticaService.getJefeMetricas(jefeId));
    }

    @GetMapping("/funcionario-dashboard/metricas")
    @PreAuthorize("hasRole('FUNCIONARIO')")
    public ResponseEntity<AnaliticaService.FuncionarioMetricasResponse> getFuncionarioMetricas(Authentication auth) {
        String funcionarioId = (String) auth.getPrincipal();
        return ResponseEntity.ok(analiticaService.getFuncionarioMetricas(funcionarioId));
    }

    @GetMapping("/cuellos-botella/{politicaId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'JEFE')")
    public ResponseEntity<AnaliticaService.CuelloBotellaResponse> getCuellosBotella(@PathVariable String politicaId) {
        return ResponseEntity.ok(analiticaService.getCuellosBotella(politicaId));
    }

    @PostMapping("/reporte/generar")
    @PreAuthorize("hasAnyRole('ADMIN', 'JEFE')")
    public ResponseEntity<byte[]> generarReporte(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "prompt", required = false) String prompt
    ) throws IOException {
        byte[] audioBytes = null;
        String contentType = null;
        if (file != null && !file.isEmpty()) {
            audioBytes = file.getBytes();
            contentType = file.getContentType();
        }

        byte[] pdfBytes = iaServiceClient.generarReportePdf(audioBytes, contentType, prompt);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reporte.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    @PostMapping("/reporte/datos")
    @PreAuthorize("hasAnyRole('ADMIN', 'JEFE')")
    public ResponseEntity<java.util.Map<String, Object>> consultarReporteDatos(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "prompt", required = false) String prompt
    ) throws IOException {
        byte[] audioBytes = null;
        String contentType = null;
        if (file != null && !file.isEmpty()) {
            audioBytes = file.getBytes();
            contentType = file.getContentType();
        }

        java.util.Map<String, Object> responseMap = iaServiceClient.consultarReporteDatos(audioBytes, contentType, prompt);
        List<java.util.Map<String, Object>> rawList = (List<java.util.Map<String, Object>>) responseMap.get("data");
        List<String> ids = new ArrayList<>();
        if (rawList != null) {
            for (java.util.Map<String, Object> item : rawList) {
                Object idObj = item.get("_id");
                if (idObj != null) {
                    ids.add(idObj.toString());
                } else {
                    Object idObj2 = item.get("id");
                    if (idObj2 != null) {
                        ids.add(idObj2.toString());
                    }
                }
            }
        }
        List<TramiteResponse> resolvedResponses = tramiteService.getResponsesForIds(ids);
        responseMap.put("data", resolvedResponses);
        return ResponseEntity.ok(responseMap);
    }
}

package com.Miproyecto.ZFlow.workflow.infrastructure.client;

import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.workflow.domain.model.EstadoTramite;
import com.Miproyecto.ZFlow.workflow.domain.model.Tramite;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@Slf4j
public class IaServiceClient {

    private final RestClient restClient;
    private final TramiteRepository tramiteRepository;
    private final UsuarioRepository usuarioRepository;

    public IaServiceClient(
            @Value("${zflow.ai.url}") String aiUrl,
            TramiteRepository tramiteRepository,
            UsuarioRepository usuarioRepository) {
        this.restClient = RestClient.builder()
                .baseUrl(aiUrl)
                .build();
        this.tramiteRepository = tramiteRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PrioridadRequest {
        private String fecha_asignacion;
        private String funcionario_id;
        private String tipo;
        private String actividad_nombre;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PrioridadResponse {
        private String prioridad;
        private Integer score;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AnalisisDocumentoResponse {
        private Boolean valido;
        private Integer scoreDiscrepancia;
        private String resumen;
        private List<String> alertas;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SugerenciaPoliticaResponse {
        private String transcripcion;
        private Boolean sugerenciaConfianza;
        private String politicaSugeridaId;
        private List<String> politicasCandidatasIds;
    }

    /**
     * Obtains the task priority from the FastAPI microservice, with a fallback calculation.
     * Uses @Cacheable for 1-minute caching.
     */
    @Cacheable(value = "prioridades", key = "#pasoActualId + '-' + (#funcionarioId != null ? #funcionarioId : 'null')")
    public PrioridadResponse getPrioridad(Instant fechaAsignacion, String funcionarioId, String tipo, String actividadNombre, String pasoActualId) {
        log.info("Calculating priority for task {}, assignee {}", pasoActualId, funcionarioId);
        try {
            PrioridadRequest req = new PrioridadRequest(
                    fechaAsignacion.toString(),
                    funcionarioId,
                    tipo,
                    actividadNombre
            );

            return restClient.post()
                    .uri("/api/ai/prioridad")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(req)
                    .retrieve()
                    .body(PrioridadResponse.class);

        } catch (Exception e) {
            log.warn("FastAPI priority service failed: {}. Falling back to local heuristic.", e.getMessage());
            return getFallbackPrioridad(fechaAsignacion, funcionarioId, tipo, actividadNombre);
        }
    }

    private PrioridadResponse getFallbackPrioridad(Instant fechaAsignacion, String funcionarioId, String tipo, String actividadNombre) {
        int score = 0;

        // 1. Antigüedad (Max 40 pts)
        long horas = Duration.between(fechaAsignacion, Instant.now()).toHours();
        if (horas > 20) {
            score += 40;
        } else if (horas > 12) {
            score += 25;
        } else if (horas > 6) {
            score += 10;
        }

        // 2. Carga de trabajo (Max 30 pts)
        long tareasPendientes = countPendingTasks(funcionarioId);
        if (tareasPendientes > 10) {
            score += 30;
        } else if (tareasPendientes > 5) {
            score += 15;
        }

        // 3. Tipo de paso (Max 30 pts)
        boolean isCritical = false;
        if (tipo != null && tipo.equalsIgnoreCase("critico")) {
            isCritical = true;
        } else if (actividadNombre != null) {
            String nameLower = actividadNombre.toLowerCase();
            List<String> keywords = List.of("aprobacion", "aprobación", "firma", "evaluacion", "evaluación", "decidir", "decision", "decisión", "crítico", "critico");
            for (String kw : keywords) {
                if (nameLower.contains(kw)) {
                    isCritical = true;
                    break;
                }
            }
        }

        if (isCritical) {
            score += 30;
        } else {
            score += 10;
        }

        score = Math.min(score, 100);

        String prioridad;
        if (score >= 70) {
            prioridad = "alta";
        } else if (score >= 40) {
            prioridad = "media";
        } else {
            prioridad = "baja";
        }

        return new PrioridadResponse(prioridad, score);
    }

    private long countPendingTasks(String funcionarioId) {
        if (funcionarioId == null || funcionarioId.isBlank()) return 0;
        try {
            Usuario user = usuarioRepository.findById(funcionarioId).orElse(null);
            if (user == null || user.getDepartamentoId() == null) return 0;
            String deptId = user.getDepartamentoId();

            return tramiteRepository.findAll().stream()
                    .filter(t -> t.getEstado() == EstadoTramite.EN_PROCESO)
                    .filter(t -> t.getHistorial().stream().anyMatch(h -> h.getFin() == null && deptId.equals(h.getDepartamentoId())))
                    .count();
        } catch (Exception e) {
            log.error("Failed to count pending tasks for fallback: {}", e.getMessage());
            return 0;
        }
    }

    public AnalisisDocumentoResponse analizarDocumento(byte[] fileBytes, String contentType, String datosFormularioJson) {
        log.info("Enviando request de análisis de documento al microservicio FastAPI");
        try {
            org.springframework.http.client.MultipartBodyBuilder builder = new org.springframework.http.client.MultipartBodyBuilder();
            builder.part("file", new org.springframework.core.io.ByteArrayResource(fileBytes) {
                @Override
                public String getFilename() {
                    return "documento.pdf";
                }
            }, MediaType.parseMediaType(contentType));
            builder.part("contexto", datosFormularioJson, MediaType.TEXT_PLAIN);

            return restClient.post()
                    .uri("/api/ai/analizar-documento")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(builder.build())
                    .retrieve()
                    .body(AnalisisDocumentoResponse.class);
        } catch (Exception e) {
            log.error("Error al analizar el documento con FastAPI: {}", e.getMessage(), e);
            return new AnalisisDocumentoResponse(
                    true,
                    0,
                    "Análisis automático no disponible (el servicio de IA se encuentra fuera de línea).",
                    List.of()
            );
        }
    }

    public SugerenciaPoliticaResponse sugerirPolitica(byte[] audioBytes, String contentType, String politicasJson) {
        log.info("Enviando request de sugerencia de política al microservicio FastAPI");
        try {
            org.springframework.http.client.MultipartBodyBuilder builder = new org.springframework.http.client.MultipartBodyBuilder();
            builder.part("file", new org.springframework.core.io.ByteArrayResource(audioBytes) {
                @Override
                public String getFilename() {
                    return "grabacion.wav";
                }
            }, MediaType.parseMediaType(contentType));
            builder.part("politicas", politicasJson, MediaType.TEXT_PLAIN);

            return restClient.post()
                    .uri("/api/ai/politica/sugerir")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(builder.build())
                    .retrieve()
                    .body(SugerenciaPoliticaResponse.class);
        } catch (Exception e) {
            log.error("Error al sugerir política con FastAPI: {}", e.getMessage(), e);
            List<String> candidateIds = List.of();
            try {
                var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                List<java.util.Map<String, String>> politicas = mapper.readValue(
                        politicasJson, 
                        new com.fasterxml.jackson.core.type.TypeReference<List<java.util.Map<String, String>>>() {}
                );
                candidateIds = politicas.stream()
                        .map(p -> p.get("id"))
                        .filter(java.util.Objects::nonNull)
                        .toList();
            } catch (Exception ex) {
                log.warn("Failed to parse policies JSON for fallback: {}", ex.getMessage());
            }

            return new SugerenciaPoliticaResponse(
                    "Reconocimiento de voz fuera de línea. Mostrando todos los trámites disponibles.",
                    false,
                    null,
                    candidateIds
            );
        }
    }

    public String transcribirAudio(byte[] audioBytes, String contentType) {
        log.info("Enviando request de transcripción al microservicio FastAPI");
        try {
            org.springframework.http.client.MultipartBodyBuilder builder = new org.springframework.http.client.MultipartBodyBuilder();
            builder.part("file", new org.springframework.core.io.ByteArrayResource(audioBytes) {
                @Override
                public String getFilename() {
                    return "grabacion.wav";
                }
            }, MediaType.parseMediaType(contentType));

            var response = restClient.post()
                    .uri("/api/ai/voz/transcribir")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(builder.build())
                    .retrieve()
                    .body(java.util.Map.class);
            
            return response != null ? (String) response.get("text") : "";
        } catch (Exception e) {
            log.error("Error al transcribir audio con FastAPI: {}", e.getMessage(), e);
            return "";
        }
    }

    public byte[] generarReportePdf(byte[] audioBytes, String contentType, String prompt) {
        log.info("Enviando request de generación de reporte al microservicio FastAPI");
        try {
            org.springframework.http.client.MultipartBodyBuilder builder = new org.springframework.http.client.MultipartBodyBuilder();
            if (audioBytes != null && audioBytes.length > 0) {
                builder.part("file", new org.springframework.core.io.ByteArrayResource(audioBytes) {
                    @Override
                    public String getFilename() {
                        return "grabacion.wav";
                    }
                }, MediaType.parseMediaType(contentType != null ? contentType : "audio/wav"));
            }
            if (prompt != null && !prompt.isBlank()) {
                builder.part("prompt", prompt, MediaType.TEXT_PLAIN);
            }

            return restClient.post()
                    .uri("/api/ai/reporte/generar")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(builder.build())
                    .retrieve()
                    .body(byte[].class);
        } catch (Exception e) {
            log.error("Error al generar el reporte PDF con FastAPI: {}", e.getMessage(), e);
            throw new RuntimeException("El servicio de IA para reportes no está disponible.", e);
        }
    }

    public java.util.Map<String, Object> consultarReporteDatos(byte[] audioBytes, String contentType, String prompt) {
        log.info("Enviando request de consulta de datos de reporte al microservicio FastAPI");
        try {
            org.springframework.http.client.MultipartBodyBuilder builder = new org.springframework.http.client.MultipartBodyBuilder();
            if (audioBytes != null && audioBytes.length > 0) {
                builder.part("file", new org.springframework.core.io.ByteArrayResource(audioBytes) {
                    @Override
                    public String getFilename() {
                        return "grabacion.wav";
                    }
                }, MediaType.parseMediaType(contentType != null ? contentType : "audio/wav"));
            }
            if (prompt != null && !prompt.isBlank()) {
                builder.part("prompt", prompt, MediaType.TEXT_PLAIN);
            }

            return restClient.post()
                    .uri("/api/ai/reporte/datos")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(builder.build())
                    .retrieve()
                    .body(java.util.Map.class);
        } catch (Exception e) {
            log.error("Error al consultar datos de reporte con FastAPI: {}", e.getMessage(), e);
            throw new RuntimeException("El servicio de IA para reportes no está disponible.", e);
        }
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class CuelloBotellaAiRequest {
        private String politicaNombre;
        private List<java.util.Map<String, Object>> actividades;
        private java.util.Map<String, Double> tiemposPromedio;
        private java.util.Map<String, Long> cargaFuncionarios;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class CuelloBotellaAiResponse {
        private List<String> sugerencias;
    }

    public List<String> analizarCuellosBotellaIa(
            String politicaNombre,
            List<java.util.Map<String, Object>> actividades,
            java.util.Map<String, Double> tiemposPromedio,
            java.util.Map<String, Long> cargaFuncionarios
    ) {
        log.info("Enviando análisis de cuellos de botella al microservicio FastAPI por IA");
        try {
            CuelloBotellaAiRequest req = new CuelloBotellaAiRequest(politicaNombre, actividades, tiemposPromedio, cargaFuncionarios);
            CuelloBotellaAiResponse res = restClient.post()
                    .uri("/api/ai/cuellos-botella")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(req)
                    .retrieve()
                    .body(CuelloBotellaAiResponse.class);
            return res != null ? res.getSugerencias() : List.of();
        } catch (Exception e) {
            log.error("Error al analizar cuellos de botella con FastAPI: {}", e.getMessage());
            return null;
        }
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class EnrutamientoRequest {
        private int carga_raw;
        private double horas_raw;
        private boolean paso_critico;
        private int documentos_count;
        private long documentos_size_bytes;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class EnrutamientoResponse {
        private int prioridadScore;
        private String prioridadLabel;
        private double riesgoDemora;
        private boolean anomaliaDetectada;
        private double anomaliaScore;
        private String rutaOptimaSugerida;
    }

    public EnrutamientoResponse analizarEnrutamientoInteligente(
            int cargaRaw,
            double horasRaw,
            boolean pasoCritico,
            int documentosCount,
            long documentosSizeBytes
    ) {
        log.info("Requesting TensorFlow intelligent routing analysis from FastAPI");
        try {
            EnrutamientoRequest req = new EnrutamientoRequest(
                    cargaRaw,
                    horasRaw,
                    pasoCritico,
                    documentosCount,
                    documentosSizeBytes
            );

            return restClient.post()
                    .uri("/api/ai/enrutamiento-inteligente")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(req)
                    .retrieve()
                    .body(EnrutamientoResponse.class);
        } catch (Exception e) {
            log.error("Error calling FastAPI enrutamiento inteligente: {}. Returning fallback.", e.getMessage());
            return new EnrutamientoResponse(
                    50,
                    "media",
                    0.25,
                    false,
                    0.10,
                    "actividad_revision"
            );
        }
    }
}

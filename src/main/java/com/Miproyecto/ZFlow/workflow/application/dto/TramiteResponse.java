package com.Miproyecto.ZFlow.workflow.application.dto;

import com.Miproyecto.ZFlow.workflow.domain.model.EstadoTramite;
import com.Miproyecto.ZFlow.workflow.domain.model.HistorialPaso;
import com.Miproyecto.ZFlow.workflow.domain.model.Tramite;
import lombok.Builder;
import lombok.Data;
import java.time.Instant;
import java.util.List;

@Data
@Builder
public class TramiteResponse {
    private String id;
    private String politicaId;
    private String politicaNombre;
    private String clienteId;
    private String clienteNombre;
    private String clienteEmail;
    private EstadoTramite estado;
    private String pasoActual;
    private String pasoActualNombre;
    private String pasoActualLaneName;
    private String s3Bucket;
    private List<HistorialPaso> historial;
    private Instant createdAt;
    private Instant updatedAt;
    private String prioridad;
    private Integer prioridadScore;

    public static TramiteResponse from(Tramite t, String politicaNombre, String pasoActualId, String pasoActualNombre, String pasoActualLaneName, String prioridad, Integer prioridadScore, String clienteNombre, String clienteEmail) {
        return TramiteResponse.builder()
            .id(t.getId())
            .politicaId(t.getPoliticaId())
            .politicaNombre(politicaNombre)
            .clienteId(t.getClienteId())
            .clienteNombre(clienteNombre)
            .clienteEmail(clienteEmail)
            .estado(t.getEstado())
            .pasoActual(pasoActualId)
            .pasoActualNombre(pasoActualNombre)
            .pasoActualLaneName(pasoActualLaneName)
            .s3Bucket(t.getS3Bucket())
            .historial(t.getHistorial())
            .createdAt(t.getCreatedAt())
            .updatedAt(t.getUpdatedAt())
            .prioridad(prioridad)
            .prioridadScore(prioridadScore)
            .build();
    }

    public static TramiteResponse from(Tramite t, String politicaNombre, String pasoActualId, String pasoActualNombre, String pasoActualLaneName, String prioridad, Integer prioridadScore) {
        return from(t, politicaNombre, pasoActualId, pasoActualNombre, pasoActualLaneName, prioridad, prioridadScore, null, null);
    }
}

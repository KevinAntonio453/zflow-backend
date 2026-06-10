package com.Miproyecto.ZFlow.workflow.application.dto;

import com.Miproyecto.ZFlow.workflow.domain.model.EstadoPolitica;
import com.Miproyecto.ZFlow.workflow.domain.model.Politica;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Public-facing policy representation. Includes the BPMN XML inline
 * (so the editor can load with one call) and the embedded activities
 * (so the list view can show "N actividades" without a second fetch).
 *
 * <p>{@code diagramaBpmn} may be null for a freshly created policy that
 * hasn't been edited yet.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PoliticaResponse {
    private String id;
    private String nombre;
    private String descripcion;
    private EstadoPolitica estado;
    private String diagramaBpmn;
    private String creadoPor;
    private List<ActividadResponse> actividades;
    private Instant createdAt;
    private Instant updatedAt;

    public static PoliticaResponse from(Politica p) {
        return PoliticaResponse.builder()
            .id(p.getId())
            .nombre(p.getNombre())
            .descripcion(p.getDescripcion())
            .estado(p.getEstado())
            .diagramaBpmn(p.getDiagramaBpmn())
            .creadoPor(p.getCreadoPor())
            .actividades(p.getActividades() == null
                ? List.of()
                : p.getActividades().stream().map(ActividadResponse::from).toList())
            .createdAt(p.getCreatedAt())
            .updatedAt(p.getUpdatedAt())
            .build();
    }
}

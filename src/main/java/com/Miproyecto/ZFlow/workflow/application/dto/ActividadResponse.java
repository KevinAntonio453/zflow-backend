package com.Miproyecto.ZFlow.workflow.application.dto;

import com.Miproyecto.ZFlow.workflow.domain.model.Actividad;
import com.Miproyecto.ZFlow.workflow.domain.model.ResponsableTipo;
import com.Miproyecto.ZFlow.workflow.domain.model.TipoFlujo;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Public-facing activity representation. Mirrors the embedded
 * {@link Actividad} document so the client can hydrate an activity
 * panel without an extra round-trip.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActividadResponse {
    private String actividadId;
    private String nombre;
    private ResponsableTipo responsableTipo;
    private String responsableId;
    private TipoFlujo tipoFlujo;
    private String laneName;
    private List<Map<String, Object>> formulario;
    private String condicionSalida;

    public static ActividadResponse from(Actividad a) {
        return ActividadResponse.builder()
            .actividadId(a.getActividadId())
            .nombre(a.getNombre())
            .responsableTipo(a.getResponsableTipo())
            .responsableId(a.getResponsableId())
            .tipoFlujo(a.getTipoFlujo())
            .laneName(a.getLaneName())
            .formulario(a.getFormulario())
            .condicionSalida(a.getCondicionSalida())
            .build();
    }
}

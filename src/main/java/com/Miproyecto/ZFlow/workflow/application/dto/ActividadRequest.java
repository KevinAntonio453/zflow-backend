package com.Miproyecto.ZFlow.workflow.application.dto;

import com.Miproyecto.ZFlow.workflow.domain.model.ResponsableTipo;
import com.Miproyecto.ZFlow.workflow.domain.model.TipoFlujo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * An activity (step) of a policy. {@code actividadId} must match the id of
 * the corresponding node in the BPMN XML so the workflow engine can
 * correlate the runtime step with the diagram node.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActividadRequest {

    @NotBlank
    @Size(max = 120)
    private String actividadId;

    @NotBlank
    @Size(max = 200)
    private String nombre;

    private ResponsableTipo responsableTipo;

    /** Optional. Required when responsableTipo = USUARIO; ignored when = DEPARTAMENTO. */
    private String responsableId;

    @NotNull
    private TipoFlujo tipoFlujo;

    /** Lane name from the BPMN diagram. Auto-resolved on save. */
    private String laneName;

    /** Flexible form definition. */
    private List<Map<String, Object>> formulario;

    /** Expression evaluated for ALTERNATIVO / ITERATIVO flows. Null otherwise. */
    private String condicionSalida;
}

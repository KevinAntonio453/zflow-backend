package com.Miproyecto.ZFlow.workflow.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin-only payload to create a new policy (workflow design).
 *
 * <p>See: planificacion.md section 7 (Políticas endpoints) and
 * especificacion_bpm.md section 11.3.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrearPoliticaRequest {

    @NotBlank
    @Size(min = 3, max = 120)
    private String nombre;

    @Size(max = 1000)
    private String descripcion;

    /**
     * Optional. The BPMN 2.0 XML produced by bpmn-js.
     * If null, the policy is created with an empty diagram and can be edited later.
     */
    private String diagramaBpmn;

    @Valid
    @Builder.Default
    private List<ActividadRequest> actividades = new ArrayList<>();
}

package com.Miproyecto.ZFlow.workflow.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Admin-only payload to update an existing policy. All fields are optional
 * (PATCH semantics): null = keep current value.
 *
 * <p>If the policy is ACTIVA and has open tramites, the update is rejected
 * with HTTP 409 (RN-06).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActualizarPoliticaRequest {

    @Size(min = 3, max = 120)
    private String nombre;

    @Size(max = 1000)
    private String descripcion;

    private String diagramaBpmn;

    @Valid
    private List<ActividadRequest> actividades;
}

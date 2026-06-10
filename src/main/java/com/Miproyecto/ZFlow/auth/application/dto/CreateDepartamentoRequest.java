package com.Miproyecto.ZFlow.auth.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Admin-only payload to create a new department.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDepartamentoRequest {

    @NotBlank
    @Size(min = 2, max = 100)
    private String nombre;

    @Size(max = 500)
    private String descripcion;

    /** Optional. A user id (rol=JEFE) that will head this department. */
    private String jefeId;
}

package com.Miproyecto.ZFlow.auth.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Admin-only payload to update an existing department. All fields optional.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateDepartamentoRequest {

    private String nombre;
    private String descripcion;
    private String jefeId;
    private Boolean activo;
}

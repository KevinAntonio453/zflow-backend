package com.Miproyecto.ZFlow.auth.application.dto;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Admin-only payload to update an existing user. All fields are optional;
 * only non-null values are applied.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUsuarioRequest {

    private String nombre;
    private String email;
    private Rol rol;
    private String departamentoId;
    private Boolean activo;
}

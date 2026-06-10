package com.Miproyecto.ZFlow.auth.application.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Admin-only payload to flip a user's {@code activo} flag.
 * Used by {@code PATCH /api/v1/usuarios/{id}/estado}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangeEstadoRequest {

    @NotNull
    private Boolean activo;
}

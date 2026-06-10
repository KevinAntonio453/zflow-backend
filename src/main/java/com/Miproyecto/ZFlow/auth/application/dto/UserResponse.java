package com.Miproyecto.ZFlow.auth.application.dto;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Safe view of a user (no password hash).
 *
 * <p>Returned by register, login, refresh and {@code GET /auth/me}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {

    private String id;
    private String nombre;
    private String email;
    private Rol rol;
    private String departamentoId;
    private Boolean activo;
}

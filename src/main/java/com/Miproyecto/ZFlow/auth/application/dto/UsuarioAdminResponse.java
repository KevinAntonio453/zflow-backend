package com.Miproyecto.ZFlow.auth.application.dto;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Admin-facing user representation. Never exposes the password hash.
 * Distinct from {@link UserResponse}, which is the user's own view
 * (subset of fields, no timestamps).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsuarioAdminResponse {

    private String id;
    private String nombre;
    private String email;
    private Rol rol;
    private String departamentoId;
    private Boolean activo;
    private Instant createdAt;

    public static UsuarioAdminResponse from(Usuario u) {
        return UsuarioAdminResponse.builder()
            .id(u.getId())
            .nombre(u.getNombre())
            .email(u.getEmail())
            .rol(u.getRol())
            .departamentoId(u.getDepartamentoId())
            .activo(u.getActivo())
            .createdAt(u.getCreatedAt())
            .build();
    }
}

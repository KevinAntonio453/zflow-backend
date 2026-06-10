package com.Miproyecto.ZFlow.auth.application.dto;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Admin-only payload to create a new user with an arbitrary role.
 * Public self-registration always yields {@link Rol#CLIENTE} and goes
 * through {@code POST /api/v1/auth/register} instead.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateUsuarioRequest {

    @NotBlank
    @Size(min = 2, max = 100)
    private String nombre;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    @Size(min = 8, max = 100)
    private String password;

    @NotNull
    private Rol rol;

    /** Optional. Required if {@code rol} is {@code JEFE} or {@code FUNCIONARIO}. */
    private String departamentoId;
}

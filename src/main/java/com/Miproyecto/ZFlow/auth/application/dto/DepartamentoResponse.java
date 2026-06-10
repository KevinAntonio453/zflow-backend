package com.Miproyecto.ZFlow.auth.application.dto;

import com.Miproyecto.ZFlow.auth.domain.model.Departamento;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Public-facing department representation. Includes {@code cantidadUsuarios}
 * so the admin UI can show a badge without a second query.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DepartamentoResponse {

    private String id;
    private String nombre;
    private String descripcion;
    private String jefeId;
    private Boolean activo;
    private Instant createdAt;
    private Long cantidadUsuarios;

    public static DepartamentoResponse from(Departamento d, long cantidadUsuarios) {
        return DepartamentoResponse.builder()
            .id(d.getId())
            .nombre(d.getNombre())
            .descripcion(d.getDescripcion())
            .jefeId(d.getJefeId())
            .activo(d.getActivo())
            .createdAt(d.getCreatedAt())
            .cantidadUsuarios(cantidadUsuarios)
            .build();
    }
}

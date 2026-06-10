package com.Miproyecto.ZFlow.shared.application.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
public class BitacoraResponse {
    private String id;
    private String usuarioNombre;
    private String usuarioEmail;
    private String accion;
    private String entidadTipo;
    private String entidadNombre;
    private Map<String, Object> detalle;
    private Instant createdAt;
}

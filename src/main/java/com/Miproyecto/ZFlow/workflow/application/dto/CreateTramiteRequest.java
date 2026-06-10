package com.Miproyecto.ZFlow.workflow.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

@Data
public class CreateTramiteRequest {
    private String id;

    @NotBlank
    private String politicaId;

    /** Form data for the first step, when it belongs to the Cliente lane. */
    private Map<String, Object> datosFormulario;
}

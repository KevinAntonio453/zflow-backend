package com.Miproyecto.ZFlow.workflow.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.util.Map;

@Data
public class CompletarPasoRequest {
    @NotBlank
    private String actividadId;
    private Map<String, Object> datosFormulario;
}

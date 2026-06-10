package com.Miproyecto.ZFlow.workflow.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.Map;

/**
 * One executed step inside a {@code Tramite}'s history.
 *
 * <p>See: especificacion_bpm.md section 11.4 (tramites.historial[]).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistorialPaso {

    @Field("actividad_id")
    private String actividadId;

    @Field("funcionario_id")
    private String funcionarioId;

    /** Form values submitted by the funcionario when completing the step. */
    @Field("datos_formulario")
    private Map<String, Object> datosFormulario;

    private Instant inicio;
    private Instant fin;
    private EstadoPaso estado;

    /** Lane where this step was executed. */
    @Field("lane_name")
    private String laneName;

    /** Department that processed this step (for traceability). */
    @Field("departamento_id")
    private String departamentoId;
}

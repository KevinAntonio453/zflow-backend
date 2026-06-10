package com.Miproyecto.ZFlow.workflow.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;

import java.util.List;
import java.util.Map;

/**
 * An activity (step) embedded inside a {@link Politica}.
 *
 * <p>See: especificacion_bpm.md section 11.3 (politicas.actividades[]).
 *
 * <p>Mirrors a node in the bpmn-js diagram. The {@code actividadId} matches
 * the node id in the XML so the workflow engine can correlate the runtime
 * step with the diagram node.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Actividad {

    @Field("actividad_id")
    private String actividadId;

    private String nombre;

    @Field("responsable_tipo")
    private ResponsableTipo responsableTipo;

    @Field("responsable_id")
    private String responsableId;

    @Field("tipo_flujo")
    private TipoFlujo tipoFlujo;

    /** Lane name from the BPMN diagram. Resolved on policy save. e.g. "Cliente", "Registro Civil" */
    @Field("lane_name")
    private String laneName;

    /** Form definition as a flexible list of fields. */
    private List<Map<String, Object>> formulario;

    /** Expression evaluated for alternative/iterative flow types. Null otherwise. */
    @Field("condicion_salida")
    private String condicionSalida;
}

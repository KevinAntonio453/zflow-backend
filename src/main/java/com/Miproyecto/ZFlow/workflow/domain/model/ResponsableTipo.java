package com.Miproyecto.ZFlow.workflow.domain.model;

/**
 * Who is responsible for executing an activity in a {@link Politica}.
 *
 * <p>See: especificacion_bpm.md section 11.3 (actividades.responsable_tipo).
 */
public enum ResponsableTipo {
    /** Responsible is a department; any active user in the department can take it. */
    DEPARTAMENTO,
    /** Responsible is a specific user. */
    USUARIO
}

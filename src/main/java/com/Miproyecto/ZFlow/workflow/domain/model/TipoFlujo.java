package com.Miproyecto.ZFlow.workflow.domain.model;

/**
 * Flow type of an activity in a {@link Politica}.
 *
 * <p>See: especificacion_bpm.md section 4 (Tipos de procesos soportados) and
 * section 11.3 (actividades).
 */
public enum TipoFlujo {
    /** Activities execute one after another. */
    SECUENCIAL,
    /** Branch selected by an exit condition. */
    ALTERNATIVO,
    /** Activities execute concurrently. */
    PARALELO,
    /** Loops back to a previous step until a condition is met. */
    ITERATIVO
}

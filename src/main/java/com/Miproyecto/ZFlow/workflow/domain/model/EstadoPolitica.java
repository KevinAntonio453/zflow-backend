package com.Miproyecto.ZFlow.workflow.domain.model;

/**
 * Lifecycle states of a {@link Politica}.
 *
 * <p>See: especificacion_bpm.md section 11.3 (politicas).
 */
public enum EstadoPolitica {
    /** Editable, not yet in production. */
    BORRADOR,
    /** Published; available to receive new tramites. */
    ACTIVA,
    /** Disabled; no new tramites accepted. */
    INACTIVA
}

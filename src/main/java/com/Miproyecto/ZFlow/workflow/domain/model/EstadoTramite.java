package com.Miproyecto.ZFlow.workflow.domain.model;

/**
 * Lifecycle states of a {@link Tramite}.
 *
 * <p>See: especificacion_bpm.md section 11.4 (tramites).
 */
public enum EstadoTramite {
    /** Just created, not yet picked up. */
    PENDIENTE,
    /** Currently being processed by a funcionario. */
    EN_PROCESO,
    /** Paused; requires user action or external input. */
    PAUSADO,
    /** All activities completed successfully. */
    COMPLETADO,
    /** Cancelled by the client before completion. */
    CANCELADO,
    /** Rejected at some step. */
    RECHAZADO
}

package com.Miproyecto.ZFlow.workflow.domain.model;

/**
 * State of a single step in a {@code Tramite}'s embedded history.
 *
 * <p>See: especificacion_bpm.md section 11.4 (tramites.historial.estado).
 */
public enum EstadoPaso {
    /** Step finished successfully. */
    COMPLETADO,
    /** Step finished with rejection. */
    RECHAZADO,
    /** Step paused pending external input. */
    PAUSADO,
    /** Step currently in progress. */
    EN_PROCESO
}


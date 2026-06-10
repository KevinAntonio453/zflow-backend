package com.Miproyecto.ZFlow.notificaciones.domain.model;

/**
 * Notification categories.
 *
 * <p>See: especificacion_bpm.md section 11.6 (notificaciones.tipo).
 */
public enum TipoNotificacion {
    /** A new task was assigned to the user. */
    TAREA_ASIGNADA,
    /** A tramite the user is involved in advanced. */
    TRAMITE_AVANCE,
    /** A tramite the user is involved in was paused. */
    TRAMITE_PAUSADO,
    /** A document is required from the user. */
    DOCUMENTO_REQUERIDO
}

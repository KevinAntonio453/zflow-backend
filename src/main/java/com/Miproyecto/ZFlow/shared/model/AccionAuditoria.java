package com.Miproyecto.ZFlow.shared.model;

/**
 * Auditable user actions.
 *
 * <p>See: especificacion_bpm.md section 19.6 (auditoria.accion).
 */
public enum AccionAuditoria {
    VER_DOCUMENTO,
    SUBIR_DOCUMENTO,
    MODIFICAR_DOCUMENTO,
    COMPLETAR_TAREA,
    CREAR_POLITICA,
    MODIFICAR_POLITICA,
    ACTIVAR_POLITICA,
    DESACTIVAR_POLITICA,
    CREAR_USUARIO,
    LOGIN,
    LOGOUT
}

package com.Miproyecto.ZFlow.auth.domain.model;

/**
 * Roles in ZFlow.
 *
 * <p>See: especificacion_bpm.md section 3 (Actores) and section 11.1 (usuarios).
 */
public enum Rol {
    /** System administrator. Full access. */
    ADMIN,
    /** Department head. Supervises a department. */
    JEFE,
    /** Government employee. Processes tasks. */
    FUNCIONARIO,
    /** External citizen. Submits tramites. */
    CLIENTE
}

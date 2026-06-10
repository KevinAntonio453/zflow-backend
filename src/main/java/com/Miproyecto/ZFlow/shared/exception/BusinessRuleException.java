package com.Miproyecto.ZFlow.shared.exception;

/**
 * Thrown when a business rule prevents an operation that is otherwise valid
 * at the data layer. Examples:
 * <ul>
 *   <li>Deleting a department that still has users assigned to it.</li>
 *   <li>Disabling the only remaining admin user.</li>
 * </ul>
 *
 * <p>Mapped to HTTP 409 by {@code GlobalExceptionHandler}.
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}

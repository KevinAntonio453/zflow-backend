package com.Miproyecto.ZFlow.shared.exception;

/**
 * Thrown when a requested resource (Usuario, Tramite, etc.) does not exist.
 *
 * <p>Handled by {@code GlobalExceptionHandler} as HTTP 404.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}

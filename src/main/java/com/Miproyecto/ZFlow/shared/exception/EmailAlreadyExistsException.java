package com.Miproyecto.ZFlow.shared.exception;

/**
 * Thrown when attempting to register a user with an email that is already
 * taken.
 *
 * <p>Handled by {@code GlobalExceptionHandler} as HTTP 409.
 */
public class EmailAlreadyExistsException extends RuntimeException {
    public EmailAlreadyExistsException(String message) {
        super(message);
    }
}

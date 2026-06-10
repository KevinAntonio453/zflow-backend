package com.Miproyecto.ZFlow.shared.exception;

/**
 * Thrown when login credentials are invalid.
 *
 * <p>Handled by {@code GlobalExceptionHandler} as HTTP 401. The same
 * exception is used for both "user not found" and "wrong password" to
 * avoid leaking which emails are registered.
 */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException(String message) {
        super(message);
    }
}

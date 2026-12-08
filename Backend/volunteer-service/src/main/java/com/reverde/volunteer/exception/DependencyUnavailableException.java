package com.reverde.volunteer.exception;

/** A required remote service (recovery-service) cannot be reached. Mapped to HTTP 503. */
public class DependencyUnavailableException extends RuntimeException {
    public DependencyUnavailableException(String message, Throwable cause) { super(message, cause); }
}

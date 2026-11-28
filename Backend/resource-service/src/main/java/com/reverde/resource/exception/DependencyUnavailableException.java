package com.reverde.resource.exception;

/** A required remote service (e.g. recovery-service) cannot be reached. Mapped to HTTP 503. */
public class DependencyUnavailableException extends RuntimeException {
    public DependencyUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}

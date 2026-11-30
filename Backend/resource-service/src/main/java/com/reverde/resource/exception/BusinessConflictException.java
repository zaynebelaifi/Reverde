package com.reverde.resource.exception;

/** A request that is valid but conflicts with the current state (duplicate name, item in use...). Mapped to HTTP 409. */
public class BusinessConflictException extends RuntimeException {
    public BusinessConflictException(String message) {
        super(message);
    }
}

package com.reverde.resource.exception;

/** Mapped to HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String entity, Object id) {
        super(entity + " " + id + " was not found");
    }
}

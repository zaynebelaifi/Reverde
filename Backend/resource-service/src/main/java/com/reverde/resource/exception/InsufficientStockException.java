package com.reverde.resource.exception;

/** Raised when an allocation asks for more units than are available. Mapped to HTTP 409. */
public class InsufficientStockException extends BusinessConflictException {

    private final int available;
    private final int requested;

    public InsufficientStockException(Long equipmentId, int available, int requested) {
        super("Equipment " + equipmentId + " has " + available + " unit(s) available, " + requested + " requested");
        this.available = available;
        this.requested = requested;
    }

    public int getAvailable() { return available; }
    public int getRequested() { return requested; }
}

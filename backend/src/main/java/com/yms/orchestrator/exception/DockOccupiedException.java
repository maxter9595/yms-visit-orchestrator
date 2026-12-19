package com.yms.orchestrator.exception;

/**
 * Thrown when a dock is already occupied or when an optimistic-lock conflict
 * is detected while assigning a dock. Maps to HTTP 409.
 */
public class DockOccupiedException extends RuntimeException {

    public DockOccupiedException(String message) {
        super(message);
    }
}

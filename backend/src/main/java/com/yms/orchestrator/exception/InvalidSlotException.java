package com.yms.orchestrator.exception;

/**
 * Thrown when a gate operation is requested without a valid (booked) yard slot.
 * Maps to HTTP 409.
 */
public class InvalidSlotException extends RuntimeException {

    public InvalidSlotException(String message) {
        super(message);
    }
}

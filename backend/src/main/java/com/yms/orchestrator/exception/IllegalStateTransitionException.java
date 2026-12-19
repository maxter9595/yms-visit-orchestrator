package com.yms.orchestrator.exception;

/**
 * Thrown when an FSM transition is not allowed (e.g. departing without
 * closing the visit first). Maps to HTTP 409.
 */
public class IllegalStateTransitionException extends RuntimeException {

    public IllegalStateTransitionException(String message) {
        super(message);
    }
}

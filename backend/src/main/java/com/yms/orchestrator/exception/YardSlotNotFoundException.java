package com.yms.orchestrator.exception;

public class YardSlotNotFoundException extends RuntimeException {

    public YardSlotNotFoundException(Long id) {
        super("Yard slot not found: " + id);
    }
}

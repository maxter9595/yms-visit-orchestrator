package com.yms.orchestrator.exception;

public class VisitNotFoundException extends RuntimeException {

    public VisitNotFoundException(Long id) {
        super("Visit not found: " + id);
    }
}

package com.yms.orchestrator.exception;

public class DockNotFoundException extends RuntimeException {

    public DockNotFoundException(Long id) {
        super("Dock not found: " + id);
    }
}

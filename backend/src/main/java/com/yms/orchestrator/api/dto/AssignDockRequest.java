package com.yms.orchestrator.api.dto;

import jakarta.validation.constraints.NotNull;

public record AssignDockRequest(
        @NotNull(message = "dockId is required") Long dockId) {
}

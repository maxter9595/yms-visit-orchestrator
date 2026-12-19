package com.yms.orchestrator.api.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateVisitRequest(
        @NotBlank(message = "vehicleId is required") String vehicleId,
        String driverName,
        Long slotId) {
}

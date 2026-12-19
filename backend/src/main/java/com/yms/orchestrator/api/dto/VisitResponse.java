package com.yms.orchestrator.api.dto;

import com.yms.orchestrator.domain.Visit;
import com.yms.orchestrator.domain.VisitStatus;

import java.time.Instant;

public record VisitResponse(
        Long id,
        String vehicleId,
        String driverName,
        VisitStatus status,
        Long slotId,
        Long dockId,
        Instant createdAt,
        Instant updatedAt,
        Long version) {

    public static VisitResponse from(Visit visit) {
        return new VisitResponse(
                visit.getId(),
                visit.getVehicleId(),
                visit.getDriverName(),
                visit.getStatus(),
                visit.getSlotId(),
                visit.getDockId(),
                visit.getCreatedAt(),
                visit.getUpdatedAt(),
                visit.getVersion());
    }
}

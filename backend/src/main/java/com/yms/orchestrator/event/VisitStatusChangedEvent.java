package com.yms.orchestrator.event;

import com.yms.orchestrator.domain.VisitStatus;

/**
 * Spring application event published whenever a visit changes status. Consumed by
 * the SSE controller to push real-time updates to the genplan frontend.
 */
public record VisitStatusChangedEvent(Long visitId, VisitStatus status) {
}

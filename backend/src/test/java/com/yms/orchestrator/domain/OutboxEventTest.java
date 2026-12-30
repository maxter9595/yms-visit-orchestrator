package com.yms.orchestrator.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxEventTest {

    @Test
    void factorySetsFieldsAndLeavesPublishedAtNull() {
        Map<String, Object> payload = Map.of("visitId", 42L, "status", "SCHEDULED");
        OutboxEvent event = OutboxEvent.of("Visit", "42", "VISIT_SCHEDULED", payload);

        assertThat(event.getAggregateType()).isEqualTo("Visit");
        assertThat(event.getAggregateId()).isEqualTo("42");
        assertThat(event.getEventType()).isEqualTo("VISIT_SCHEDULED");
        assertThat(event.getPayload()).isEqualTo(payload);
        assertThat(event.getCreatedAt()).isNotNull();
        assertThat(event.getPublishedAt()).isNull();
    }

    @Test
    void setPublishedAtMarksEventPublished() {
        OutboxEvent event = OutboxEvent.of("Visit", "1", "VISIT_CREATED", Map.of());
        Instant published = Instant.parse("2026-01-01T10:00:00Z");
        event.setPublishedAt(published);

        assertThat(event.getPublishedAt()).isEqualTo(published);
    }
}

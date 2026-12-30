package com.yms.orchestrator.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class YardSlotTest {

    @Test
    void gettersAndSettersReflectAssignedValues() {
        YardSlot slot = new YardSlot();
        slot.setId(1L);
        Instant from = Instant.parse("2026-01-01T08:00:00Z");
        Instant to = Instant.parse("2026-01-01T09:00:00Z");
        slot.setTimeFrom(from);
        slot.setTimeTo(to);
        slot.setStatus(YardSlot.Status.BOOKED);
        slot.setDockId(7L);

        assertThat(slot.getId()).isEqualTo(1L);
        assertThat(slot.getTimeFrom()).isEqualTo(from);
        assertThat(slot.getTimeTo()).isEqualTo(to);
        assertThat(slot.getStatus()).isEqualTo(YardSlot.Status.BOOKED);
        assertThat(slot.getDockId()).isEqualTo(7L);
    }

    @Test
    void newSlotHasNullFieldsByDefault() {
        YardSlot slot = new YardSlot();

        assertThat(slot.getId()).isNull();
        assertThat(slot.getTimeFrom()).isNull();
        assertThat(slot.getTimeTo()).isNull();
        assertThat(slot.getStatus()).isNull();
        assertThat(slot.getDockId()).isNull();
    }

    @Test
    void statusEnumHasFreeBookedExpired() {
        assertThat(YardSlot.Status.values())
                .containsExactly(YardSlot.Status.FREE, YardSlot.Status.BOOKED, YardSlot.Status.EXPIRED);
    }
}

package com.yms.orchestrator;

import com.yms.orchestrator.api.dto.CreateVisitRequest;
import com.yms.orchestrator.domain.VisitStatus;
import com.yms.orchestrator.event.VisitStatusChangedEvent;
import com.yms.orchestrator.service.VisitService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the SSE pipeline's source: every status change publishes a
 * {@link VisitStatusChangedEvent}.
 */
class VisitStatusChangedEventTest extends AbstractIntegrationTest {

    @Autowired
    VisitService visitService;

    @Autowired
    CapturingListener capturingListener;

    @TestConfiguration
    static class Config {
        @Bean
        CapturingListener capturingListener() {
            return new CapturingListener();
        }
    }

    static class CapturingListener {
        final List<VisitStatusChangedEvent> events = new CopyOnWriteArrayList<>();

        @EventListener
        void on(VisitStatusChangedEvent event) {
            events.add(event);
        }
    }

    @Test
    void createAndSchedulePublishStatusChangedEvents() {
        var created = visitService.createVisit(new CreateVisitRequest("TRUCK-EVT", "Ivan", null));
        visitService.schedule(created.id());

        assertThat(capturingListener.events)
                .anyMatch(e -> e.visitId().equals(created.id()) && e.status() == VisitStatus.CREATED);
        assertThat(capturingListener.events)
                .anyMatch(e -> e.visitId().equals(created.id()) && e.status() == VisitStatus.SCHEDULED);
    }
}

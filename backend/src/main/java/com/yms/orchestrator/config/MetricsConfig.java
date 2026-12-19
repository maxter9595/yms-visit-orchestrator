package com.yms.orchestrator.config;

import com.yms.orchestrator.repository.OutboxRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Custom Micrometer metrics. Timers/counters are registered inside the service
 * and exception handler; the outbox backlog is exposed here as a gauge.
 */
@Configuration
public class MetricsConfig {

    @Bean
    public Gauge outboxPendingGauge(MeterRegistry meterRegistry, OutboxRepository outboxRepository) {
        return Gauge.builder("outbox_pending", outboxRepository,
                        repo -> repo.countByPublishedAtIsNull())
                .description("Number of outbox events not yet published")
                .register(meterRegistry);
    }
}

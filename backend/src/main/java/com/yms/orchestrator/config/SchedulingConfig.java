package com.yms.orchestrator.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables the outbox poller. Disabled in tests so that {@code OutboxPublisher}
 * is invoked deterministically and only when a test asks for it.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "yms.outbox.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}

package com.yms.orchestrator.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class SchedulingConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SchedulingConfig.class);

    @Test
    void registeredByDefault() {
        runner.run(context -> assertThat(context).hasSingleBean(SchedulingConfig.class));
    }

    @Test
    void notRegisteredWhenSchedulingDisabled() {
        runner.withPropertyValues("yms.outbox.scheduling.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(SchedulingConfig.class));
    }
}

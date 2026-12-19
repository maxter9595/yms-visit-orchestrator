package com.yms.orchestrator;

import com.yms.orchestrator.domain.Dock;
import com.yms.orchestrator.domain.Visit;
import com.yms.orchestrator.domain.VisitStatus;
import com.yms.orchestrator.repository.DockRepository;
import com.yms.orchestrator.repository.VisitRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.function.BooleanSupplier;

/**
 * Shared Testcontainers base: PostgreSQL + Kafka + Redis are started once and
 * reused by all integration tests. Common test properties are registered as
 * dynamic properties so that every context (including subclasses that override
 * {@code @SpringBootTest} properties) gets them.
 */
@SpringBootTest
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("yms")
            .withUsername("yms")
            .withPassword("yms");

    static final KafkaContainer KAFKA = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.5.0"));

    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine")
            .withExposedPorts(6379);

    static {
        POSTGRES.start();
        KAFKA.start();
        REDIS.start();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        // deterministic tests: no scheduled outbox poller, fast Kafka retries
        registry.add("yms.outbox.scheduling.enabled", () -> "false");
        registry.add("yms.kafka.retry.initial-interval-ms", () -> "200");
        registry.add("yms.kafka.retry.max-interval-ms", () -> "500");
        registry.add("yms.kafka.retry.max-elapsed-ms", () -> "2000");
    }

    @Autowired
    protected VisitRepository visitRepository;

    @Autowired
    protected DockRepository dockRepository;

    protected Visit createVisitIn(VisitStatus status) {
        Visit visit = new Visit();
        visit.setVehicleId("TRUCK-" + System.nanoTime());
        visit.setDriverName("Driver");
        visit.setStatus(status);
        return visitRepository.saveAndFlush(visit);
    }

    protected Dock createDock() {
        Dock dock = new Dock();
        dock.setName("DOCK-T-" + System.nanoTime());
        dock.setStatus(Dock.Status.FREE);
        return dockRepository.saveAndFlush(dock);
    }

    protected static void awaitTrue(Duration timeout, BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + timeout.toMillis();
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        throw new AssertionError("Condition not satisfied within " + timeout);
    }
}

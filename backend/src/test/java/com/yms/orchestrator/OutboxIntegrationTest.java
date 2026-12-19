package com.yms.orchestrator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yms.orchestrator.api.dto.CreateVisitRequest;
import com.yms.orchestrator.domain.Visit;
import com.yms.orchestrator.domain.VisitStatus;
import com.yms.orchestrator.integration.TmsEventConsumer;
import com.yms.orchestrator.integration.TripEvent;
import com.yms.orchestrator.repository.OutboxRepository;
import com.yms.orchestrator.repository.ProcessedShipmentRepository;
import com.yms.orchestrator.service.OutboxPublisher;
import com.yms.orchestrator.service.VisitService;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end outbox + Kafka tests against real PostgreSQL and Kafka containers:
 * outbox rows are created on status change, published to {@code tms.visit.events},
 * consumed idempotently from {@code tms.trip.events}, and failed messages are
 * retried then moved to the DLQ.
 */
class OutboxIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    VisitService visitService;

    @Autowired
    OutboxPublisher outboxPublisher;

    @Autowired
    KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    OutboxRepository outboxRepository;

    @Autowired
    ProcessedShipmentRepository processedShipmentRepository;

    @Value("${spring.kafka.bootstrap-servers}")
    String bootstrapServers;

    @Test
    void statusChangeCreatesOutboxEvent() {
        var created = visitService.createVisit(new CreateVisitRequest("TRUCK-1", "Ivan", null));

        assertThat(outboxRepository.findAll())
                .anyMatch(e -> e.getAggregateId().equals(String.valueOf(created.id()))
                        && "VisitStatusChanged".equals(e.getEventType()));
    }

    @Test
    void outboxPublisherPublishesToKafka() throws Exception {
        visitService.createVisit(new CreateVisitRequest("TRUCK-2", "Petr", null));

        outboxPublisher.publishPending();

        boolean found;
        try (KafkaConsumer<String, String> consumer = newConsumer("test-publisher")) {
            consumer.subscribe(List.of(OutboxPublisher.VISIT_EVENTS_TOPIC));
            long deadline = System.currentTimeMillis() + 15_000;
            found = false;
            while (System.currentTimeMillis() < deadline && !found) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
                for (ConsumerRecord<String, String> record : records.records(OutboxPublisher.VISIT_EVENTS_TOPIC)) {
                    if (record.value() != null && record.value().contains("TRUCK-2")) {
                        found = true;
                        break;
                    }
                }
            }
        }
        assertThat(found).as("VisitStatusChanged for TRUCK-2 must reach tms.visit.events").isTrue();

        awaitTrue(Duration.ofSeconds(10),
                () -> outboxRepository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc().isEmpty());
    }

    @Test
    void consumerIsIdempotentByShipmentId() throws Exception {
        Visit visit = createVisitIn(VisitStatus.CREATED);
        String payload = objectMapper.writeValueAsString(
                new TripEvent(TripEvent.TYPE_TRIP_DEPARTED, "SHIP-1", visit.getId()));

        kafkaTemplate.send(TmsEventConsumer.TRIP_EVENTS_TOPIC, "SHIP-1", payload).get();
        kafkaTemplate.send(TmsEventConsumer.TRIP_EVENTS_TOPIC, "SHIP-1", payload).get();

        awaitTrue(Duration.ofSeconds(15),
                () -> visitRepository.findById(visit.getId()).orElseThrow().getStatus() == VisitStatus.SCHEDULED);

        assertThat(processedShipmentRepository.existsByShipmentId("SHIP-1")).isTrue();

        long scheduleEvents = outboxRepository.findAll().stream()
                .filter(e -> e.getAggregateId().equals(String.valueOf(visit.getId())))
                .filter(e -> "VisitStatusChanged".equals(e.getEventType()))
                .count();
        assertThat(scheduleEvents).as("schedule must be applied exactly once").isEqualTo(1);
    }

    @Test
    void invalidEventIsRetriedThenMovedToDlq() throws Exception {
        String payload = objectMapper.writeValueAsString(
                new TripEvent(TripEvent.TYPE_TRIP_DEPARTED, "SHIP-BAD", 999_999L));
        kafkaTemplate.send(TmsEventConsumer.TRIP_EVENTS_TOPIC, "SHIP-BAD", payload).get();

        String dlqTopic = TmsEventConsumer.TRIP_EVENTS_TOPIC + ".DLT";
        awaitTrue(Duration.ofSeconds(30), () -> topicContainsKey(dlqTopic, "SHIP-BAD"));
    }

    private boolean topicContainsKey(String topic, String key) {
        try (KafkaConsumer<String, String> consumer = newConsumer("test-check-" + System.nanoTime())) {
            consumer.subscribe(List.of(topic));
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(1500));
            for (ConsumerRecord<String, String> record : records.records(topic)) {
                if (key.equals(record.key())) {
                    return true;
                }
            }
            return false;
        }
    }

    private KafkaConsumer<String, String> newConsumer(String groupId) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
        return new KafkaConsumer<>(props);
    }
}

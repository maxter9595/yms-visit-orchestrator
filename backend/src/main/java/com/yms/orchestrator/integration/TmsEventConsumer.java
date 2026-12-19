package com.yms.orchestrator.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yms.orchestrator.domain.ProcessedShipment;
import com.yms.orchestrator.repository.ProcessedShipmentRepository;
import com.yms.orchestrator.service.VisitService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Consumes inbound TMS trip events from {@code tms.trip.events} and drives the
 * visit FSM. Processing is idempotent per {@code shipmentId}: a re-delivered
 * event is ignored once its shipmentId is recorded.
 *
 * <p>The listener is {@link Transactional}: the idempotency marker and the FSM
 * transition (plus its outbox row) commit atomically.
 */
@Component
public class TmsEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TmsEventConsumer.class);

    public static final String TRIP_EVENTS_TOPIC = "tms.trip.events";

    private final ObjectMapper objectMapper;
    private final ProcessedShipmentRepository processedShipmentRepository;
    private final VisitService visitService;

    public TmsEventConsumer(ObjectMapper objectMapper,
                            ProcessedShipmentRepository processedShipmentRepository,
                            VisitService visitService) {
        this.objectMapper = objectMapper;
        this.processedShipmentRepository = processedShipmentRepository;
        this.visitService = visitService;
    }

    @KafkaListener(topics = TRIP_EVENTS_TOPIC, groupId = "yms-orchestrator")
    @Transactional
    public void onTripEvent(String message) {
        TripEvent event = parse(message);

        if (processedShipmentRepository.existsByShipmentId(event.shipmentId())) {
            log.info("Ignoring duplicate shipment event shipmentId={}", event.shipmentId());
            return;
        }

        processedShipmentRepository.save(
                new ProcessedShipment(event.shipmentId(), event.visitId(), Instant.now()));

        switch (event.type()) {
            case TripEvent.TYPE_TRIP_DEPARTED -> visitService.schedule(event.visitId());
            case TripEvent.TYPE_TRIP_REJECTED -> visitService.reject(event.visitId());
            default -> throw new IllegalArgumentException("Unknown trip event type: " + event.type());
        }

        log.info("Processed trip event type={} shipmentId={} visitId={}",
                event.type(), event.shipmentId(), event.visitId());
    }

    private TripEvent parse(String message) {
        try {
            return objectMapper.readValue(message, TripEvent.class);
        } catch (Exception e) {
            log.error("Malformed trip event payload, routing to DLQ: {}", message);
            throw new IllegalArgumentException("Malformed trip event payload", e);
        }
    }
}

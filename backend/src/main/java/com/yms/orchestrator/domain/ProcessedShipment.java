package com.yms.orchestrator.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Idempotency guard for inbound TMS events. Each {@code shipmentId} is processed
 * exactly once; a re-delivered event with a known shipmentId is ignored.
 */
@Entity
@Table(name = "processed_shipment")
public class ProcessedShipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "shipment_id", nullable = false, unique = true, length = 100)
    private String shipmentId;

    @Column(name = "visit_id", nullable = false)
    private Long visitId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    protected ProcessedShipment() {
    }

    public ProcessedShipment(String shipmentId, Long visitId, Instant processedAt) {
        this.shipmentId = shipmentId;
        this.visitId = visitId;
        this.processedAt = processedAt;
    }

    public Long getId() {
        return id;
    }

    public String getShipmentId() {
        return shipmentId;
    }

    public Long getVisitId() {
        return visitId;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}

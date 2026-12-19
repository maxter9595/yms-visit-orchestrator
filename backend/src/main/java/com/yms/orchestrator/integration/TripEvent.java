package com.yms.orchestrator.integration;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Inbound TMS event. {@code type} is one of {@code TRIP_DEPARTED} or
 * {@code TRIP_REJECTED}; {@code shipmentId} is the idempotency key.
 */
public record TripEvent(
        @JsonProperty("type") String type,
        @JsonProperty("shipmentId") String shipmentId,
        @JsonProperty("visitId") Long visitId) {

    public static final String TYPE_TRIP_DEPARTED = "TRIP_DEPARTED";
    public static final String TYPE_TRIP_REJECTED = "TRIP_REJECTED";
}

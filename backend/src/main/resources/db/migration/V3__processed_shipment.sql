-- V3: idempotency guard for inbound TMS events (unique shipmentId).

CREATE TABLE processed_shipment (
    id           BIGSERIAL PRIMARY KEY,
    shipment_id  VARCHAR(100) NOT NULL UNIQUE,
    visit_id     BIGINT NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL
);

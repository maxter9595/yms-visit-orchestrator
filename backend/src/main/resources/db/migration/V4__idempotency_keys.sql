-- V4: idempotency keys for POST /api/visits.

CREATE TABLE idempotency_keys (
    id               BIGSERIAL PRIMARY KEY,
    idempotency_key  VARCHAR(128) NOT NULL UNIQUE,
    response_body    TEXT,
    created_at       TIMESTAMPTZ NOT NULL
);

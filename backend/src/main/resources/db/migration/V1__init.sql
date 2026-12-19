-- V1: core YMS schema (gate, dock, yard_slot, visit) plus seed data.

CREATE TABLE gate (
    id     BIGSERIAL PRIMARY KEY,
    name   VARCHAR(50) NOT NULL UNIQUE,
    type   VARCHAR(10) NOT NULL,
    status VARCHAR(10) NOT NULL
);

CREATE TABLE dock (
    id      BIGSERIAL PRIMARY KEY,
    name    VARCHAR(50) NOT NULL UNIQUE,
    status  VARCHAR(20) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE yard_slot (
    id        BIGSERIAL PRIMARY KEY,
    time_from TIMESTAMPTZ NOT NULL,
    time_to   TIMESTAMPTZ NOT NULL,
    status    VARCHAR(20) NOT NULL,
    dock_id   BIGINT
);

CREATE TABLE visit (
    id          BIGSERIAL PRIMARY KEY,
    vehicle_id  VARCHAR(50) NOT NULL,
    driver_name VARCHAR(100),
    status      VARCHAR(20) NOT NULL,
    slot_id     BIGINT,
    dock_id     BIGINT,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL,
    version     BIGINT NOT NULL DEFAULT 0
);

-- Seed gates: one entry, one exit.
INSERT INTO gate (name, type, status) VALUES
    ('GATE-ENTRY', 'ENTRY', 'CLOSED'),
    ('GATE-EXIT',  'EXIT',  'CLOSED');

-- Seed docks (enough for the k6 happy path to avoid artificial conflicts).
INSERT INTO dock (name, status, version)
SELECT 'DOCK-' || i, 'FREE', 0
FROM generate_series(1, 50) AS i;

-- Seed yard slots (one hour windows, referencing the seeded docks).
INSERT INTO yard_slot (time_from, time_to, status, dock_id)
SELECT now() + (i || ' hours')::interval,
       now() + ((i + 1) || ' hours')::interval,
       'FREE',
       ((i % 50) + 1)
FROM generate_series(1, 500) AS i;

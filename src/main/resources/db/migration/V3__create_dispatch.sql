-- A slot is taken by a pending offer or an order being carried, so a rider is never offered too much.
ALTER TABLE riders
    ADD COLUMN slots_in_use integer NOT NULL DEFAULT 0,
    ADD CONSTRAINT riders_within_capacity CHECK (slots_in_use BETWEEN 0 AND capacity);

CREATE TABLE offers (
    id         uuid PRIMARY KEY,
    order_id   uuid        NOT NULL REFERENCES orders (id),
    rider_id   uuid        NOT NULL REFERENCES riders (id),
    status     text        NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'EXPIRED', 'CANCELLED')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    expires_at timestamptz NOT NULL
);

-- An order can be offered to, or accepted by, only one rider at a time.
CREATE UNIQUE INDEX offers_one_live_per_order ON offers (order_id) WHERE status IN ('PENDING', 'ACCEPTED');
CREATE INDEX offers_pending_by_rider ON offers (rider_id) WHERE status = 'PENDING';
CREATE INDEX offers_by_order ON offers (order_id, rider_id);

-- Orders waiting for the dispatch worker. An order appears at most once.
CREATE TABLE dispatch_queue (
    order_id uuid PRIMARY KEY REFERENCES orders (id),
    run_at   timestamptz NOT NULL
);

CREATE INDEX dispatch_queue_run_at ON dispatch_queue (run_at);

CREATE TABLE orders (
    id              uuid PRIMARY KEY,
    customer_id     uuid        NOT NULL REFERENCES accounts (id),
    restaurant_id   uuid        NOT NULL REFERENCES restaurants (id),
    rider_id        uuid REFERENCES riders (id),
    status          text        NOT NULL
        CHECK (status IN ('PLACED', 'ACCEPTED', 'READY', 'PICKED_UP', 'DELIVERED', 'CANCELLED')),
    delivery_lat    double precision,
    delivery_lng    double precision,
    paid_at         timestamptz,
    idempotency_key text        NOT NULL,
    created_at      timestamptz NOT NULL,
    CONSTRAINT orders_idempotency UNIQUE (customer_id, idempotency_key),
    CONSTRAINT orders_accepted_only_when_paid CHECK (status IN ('PLACED', 'CANCELLED') OR paid_at IS NOT NULL),
    CONSTRAINT orders_carried_only_by_a_rider CHECK (status NOT IN ('PICKED_UP', 'DELIVERED') OR rider_id IS NOT NULL)
);

CREATE TABLE order_items (
    order_id uuid           NOT NULL REFERENCES orders (id),
    position integer        NOT NULL,
    name     text           NOT NULL,
    quantity integer        NOT NULL CHECK (quantity > 0),
    price    numeric(10, 2) NOT NULL CHECK (price > 0),
    PRIMARY KEY (order_id, position)
);

CREATE TABLE order_status_history (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id   uuid        NOT NULL REFERENCES orders (id),
    status     text        NOT NULL,
    -- Empty when the system made the change, for example after a payment.
    changed_by uuid REFERENCES accounts (id),
    changed_at timestamptz NOT NULL
);

CREATE INDEX order_status_history_order ON order_status_history (order_id, id);

-- The primary key is the provider's event id, so an event can only be processed once.
CREATE TABLE payment_events (
    id          text PRIMARY KEY,
    -- Checked at commit, because the event is recorded before the order is looked up.
    order_id    uuid           NOT NULL REFERENCES orders (id) DEFERRABLE INITIALLY DEFERRED,
    amount      numeric(12, 2) NOT NULL,
    received_at timestamptz    NOT NULL
);

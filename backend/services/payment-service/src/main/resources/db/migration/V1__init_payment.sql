-- Amounts are integers in minor units (1 TND = 1000 millimes).
CREATE TABLE payment (
    id                 UUID PRIMARY KEY,
    booking_id         UUID         NOT NULL,
    customer_id        UUID         NOT NULL,
    amount             BIGINT NOT NULL,
    currency           VARCHAR(3)   NOT NULL,
    status             VARCHAR(32)  NOT NULL,
    provider           VARCHAR(32)  NOT NULL,
    provider_reference VARCHAR(255),
    checkout_url       VARCHAR(1024),
    idempotency_key    VARCHAR(128) NOT NULL,
    expires_at         TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_payment_booking UNIQUE (booking_id),
    CONSTRAINT uk_payment_idempotency UNIQUE (idempotency_key),
    CONSTRAINT uk_payment_provider_reference UNIQUE (provider, provider_reference)
);

CREATE INDEX idx_payment_customer ON payment (customer_id);
CREATE INDEX idx_payment_status_expires ON payment (status, expires_at);

CREATE TABLE payment_attempt (
    id                 UUID PRIMARY KEY,
    payment_id         UUID        NOT NULL REFERENCES payment (id),
    provider           VARCHAR(32) NOT NULL,
    provider_reference VARCHAR(255),
    status             VARCHAR(32) NOT NULL,
    error_code         VARCHAR(64),
    error_message      VARCHAR(512),
    created_at         TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_payment_attempt_payment ON payment_attempt (payment_id);

CREATE TABLE refund (
    id                 UUID PRIMARY KEY,
    payment_id         UUID           NOT NULL REFERENCES payment (id),
    amount             BIGINT NOT NULL,
    currency           VARCHAR(3)     NOT NULL,
    status             VARCHAR(32)    NOT NULL,
    reason             VARCHAR(500),
    provider_refund_id VARCHAR(255),
    requested_by       VARCHAR(128),
    idempotency_key    VARCHAR(128)   NOT NULL,
    requested_at       TIMESTAMPTZ    NOT NULL,
    updated_at         TIMESTAMPTZ    NOT NULL,
    completed_at       TIMESTAMPTZ,
    version            BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uk_refund_idempotency UNIQUE (idempotency_key)
);

CREATE INDEX idx_refund_payment ON refund (payment_id);
CREATE INDEX idx_refund_status ON refund (status, requested_at);

CREATE TABLE payment_webhook_event (
    id                 UUID PRIMARY KEY,
    provider           VARCHAR(32)  NOT NULL,
    event_id           VARCHAR(255) NOT NULL,
    event_type         VARCHAR(64)  NOT NULL,
    provider_reference VARCHAR(255),
    payload            TEXT         NOT NULL,
    processing_status  VARCHAR(32)  NOT NULL,
    message            VARCHAR(512),
    received_at        TIMESTAMPTZ  NOT NULL,
    processed_at       TIMESTAMPTZ,
    CONSTRAINT uk_webhook_provider_event UNIQUE (provider, event_id)
);

CREATE INDEX idx_webhook_reference ON payment_webhook_event (provider, provider_reference);

CREATE TABLE outbox_event (
    id             UUID PRIMARY KEY,
    sequence       BIGINT GENERATED ALWAYS AS IDENTITY,
    aggregate_type VARCHAR(64)  NOT NULL,
    aggregate_id   VARCHAR(64)  NOT NULL,
    event_type     VARCHAR(128) NOT NULL,
    payload        TEXT         NOT NULL,
    correlation_id VARCHAR(64),
    occurred_at    TIMESTAMPTZ  NOT NULL,
    published_at   TIMESTAMPTZ,
    attempts       INTEGER      NOT NULL DEFAULT 0,
    last_error     TEXT
);

CREATE INDEX idx_outbox_unpublished ON outbox_event (sequence) WHERE published_at IS NULL;

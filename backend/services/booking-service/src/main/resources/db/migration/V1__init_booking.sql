-- Booking service schema (booking_db). Owned exclusively by booking-service.
-- Amounts are integers in minor units (1 TND = 1000 millimes).

CREATE TABLE activity_schedule (
    id              UUID PRIMARY KEY,
    activity_id     UUID          NOT NULL,
    provider_id     UUID          NOT NULL,
    activity_title  VARCHAR(255)  NOT NULL,
    start_at        TIMESTAMPTZ   NOT NULL,
    end_at          TIMESTAMPTZ   NOT NULL,
    capacity        INTEGER       NOT NULL,
    reserved        INTEGER       NOT NULL DEFAULT 0,
    price_amount    BIGINT NOT NULL,
    price_currency  VARCHAR(3)    NOT NULL,
    status          VARCHAR(16)   NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL,
    updated_at      TIMESTAMPTZ   NOT NULL,
    CONSTRAINT schedule_capacity_positive CHECK (capacity > 0),
    CONSTRAINT schedule_reserved_within_capacity CHECK (reserved >= 0 AND reserved <= capacity),
    CONSTRAINT schedule_price_positive CHECK (price_amount > 0),
    CONSTRAINT schedule_time_order CHECK (end_at > start_at)
);

CREATE INDEX idx_schedule_activity_start ON activity_schedule (activity_id, start_at);
CREATE INDEX idx_schedule_provider ON activity_schedule (provider_id);

CREATE TABLE booking (
    id                    UUID PRIMARY KEY,
    schedule_id           UUID          NOT NULL REFERENCES activity_schedule (id),
    activity_id           UUID          NOT NULL,
    provider_id           UUID          NOT NULL,
    customer_id           UUID          NOT NULL,
    activity_title        VARCHAR(255)  NOT NULL,
    unit_price_amount     BIGINT NOT NULL,
    unit_price_currency   VARCHAR(3)    NOT NULL,
    participants_count    INTEGER       NOT NULL,
    total_amount          BIGINT NOT NULL,
    total_currency        VARCHAR(3)    NOT NULL,
    status                VARCHAR(32)   NOT NULL,
    hold_expires_at       TIMESTAMPTZ,
    idempotency_key       VARCHAR(128),
    created_at            TIMESTAMPTZ   NOT NULL,
    updated_at            TIMESTAMPTZ   NOT NULL,
    version               BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT booking_participants_positive CHECK (participants_count > 0),
    CONSTRAINT booking_total_positive CHECK (total_amount > 0),
    CONSTRAINT booking_idempotency_unique UNIQUE (customer_id, idempotency_key)
);

CREATE INDEX idx_booking_customer ON booking (customer_id, created_at DESC);
CREATE INDEX idx_booking_provider ON booking (provider_id, created_at DESC);
CREATE INDEX idx_booking_schedule ON booking (schedule_id);
CREATE INDEX idx_booking_hold_expiry ON booking (hold_expires_at)
    WHERE status = 'PENDING_PAYMENT';

CREATE TABLE booking_participant (
    id         UUID PRIMARY KEY,
    booking_id UUID        NOT NULL REFERENCES booking (id) ON DELETE CASCADE,
    full_name  VARCHAR(255) NOT NULL,
    age_group  VARCHAR(16) NOT NULL
);

CREATE INDEX idx_booking_participant_booking ON booking_participant (booking_id);

CREATE TABLE booking_status_history (
    id          UUID PRIMARY KEY,
    booking_id  UUID        NOT NULL REFERENCES booking (id) ON DELETE CASCADE,
    from_status VARCHAR(32),
    to_status   VARCHAR(32) NOT NULL,
    changed_by  VARCHAR(128),
    reason      VARCHAR(512),
    changed_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_booking_history_booking ON booking_status_history (booking_id, changed_at);

CREATE TABLE booking_cancellation (
    id           UUID PRIMARY KEY,
    booking_id   UUID         NOT NULL UNIQUE REFERENCES booking (id),
    requested_by VARCHAR(128) NOT NULL,
    reason       VARCHAR(512),
    cancelled_at TIMESTAMPTZ  NOT NULL
);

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

-- What booking needs to know of an activity and its provider, copied from their events.
CREATE TABLE activity_copy (
    activity_id         UUID PRIMARY KEY,
    provider_id         UUID         NOT NULL,
    status              VARCHAR(16)  NOT NULL,
    title               VARCHAR(255) NOT NULL,
    duration_minutes    INTEGER      NOT NULL,
    min_participants    INTEGER      NOT NULL,
    max_participants    INTEGER      NOT NULL,
    price_amount        BIGINT       NOT NULL,
    price_currency      VARCHAR(3)   NOT NULL,
    cancellation_policy VARCHAR(16),
    version             BIGINT       NOT NULL
);

CREATE TABLE provider_copy (
    provider_id UUID PRIMARY KEY,
    status      VARCHAR(16) NOT NULL,
    version     BIGINT      NOT NULL
);

CREATE TABLE processed_event (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- A session costs what its activity costs, unless it has a lower price of its own.
ALTER TABLE activity_schedule ALTER COLUMN price_amount DROP NOT NULL;
ALTER TABLE activity_schedule ADD COLUMN booking_closes_at TIMESTAMPTZ;
UPDATE activity_schedule SET booking_closes_at = start_at - interval '12 hours';
ALTER TABLE activity_schedule
    ALTER COLUMN booking_closes_at SET NOT NULL,
    ADD CONSTRAINT schedule_closes_before_start CHECK (booking_closes_at <= start_at);

CREATE INDEX idx_schedule_provider_start ON activity_schedule (provider_id, start_at);
DROP INDEX idx_schedule_provider;

ALTER TABLE booking
    ADD COLUMN session_start_at    TIMESTAMPTZ,
    ADD COLUMN session_end_at      TIMESTAMPTZ,
    ADD COLUMN cancellation_policy VARCHAR(16),
    ADD COLUMN contact_name        VARCHAR(120),
    ADD COLUMN contact_phone       VARCHAR(32),
    ADD COLUMN adults              INTEGER,
    ADD COLUMN children            INTEGER;

UPDATE booking b
   SET session_start_at = s.start_at, session_end_at = s.end_at,
       contact_name = (SELECT left(p.full_name, 120) FROM booking_participant p WHERE p.booking_id = b.id ORDER BY p.age_group <> 'ADULT', p.id LIMIT 1),
       children = (SELECT count(*) FROM booking_participant p WHERE p.booking_id = b.id AND p.age_group <> 'ADULT')
  FROM activity_schedule s WHERE s.id = b.schedule_id;
UPDATE booking SET adults = participants_count - children;
-- A failed attempt no longer ends a booking, so the state is gone. These gave their places back, like expired ones.
UPDATE booking SET status = 'EXPIRED' WHERE status = 'PAYMENT_FAILED';
UPDATE booking_status_history SET to_status = 'EXPIRED' WHERE to_status = 'PAYMENT_FAILED';
UPDATE booking_status_history SET from_status = 'EXPIRED' WHERE from_status = 'PAYMENT_FAILED';

ALTER TABLE booking
    ALTER COLUMN session_start_at SET NOT NULL,
    ALTER COLUMN session_end_at SET NOT NULL,
    ALTER COLUMN adults SET NOT NULL,
    ALTER COLUMN children SET NOT NULL,
    ADD CONSTRAINT booking_people CHECK (adults >= 0 AND children >= 0 AND adults + children = participants_count);

-- Only the person who books is named now (ADR-0020).
DROP TABLE booking_participant;

CREATE INDEX idx_booking_to_complete ON booking (session_end_at) WHERE status = 'CONFIRMED';

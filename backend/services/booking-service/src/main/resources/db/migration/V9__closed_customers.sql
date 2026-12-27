-- Who closed the account, or is just doing it. identity-service decides; this is a copy (ADR-0026).
CREATE TABLE customer_closure (
    customer_id  UUID PRIMARY KEY,
    -- identity-service asked and may close the account until then: no new bookings meanwhile.
    paused_until TIMESTAMPTZ,
    closed       BOOLEAN NOT NULL DEFAULT false,
    version      BIGINT  NOT NULL DEFAULT -1
);

CREATE INDEX idx_booking_provider_start ON booking (provider_id, session_start_at);

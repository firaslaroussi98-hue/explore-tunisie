-- identity-service asked and may close the account of this provider until then: no new bookings meanwhile (ADR-0028).
CREATE TABLE provider_pause (
    provider_id  UUID PRIMARY KEY,
    paused_until TIMESTAMPTZ NOT NULL
);

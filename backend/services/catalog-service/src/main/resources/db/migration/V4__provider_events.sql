-- One topic per aggregate keeps its events in order. Empty: the event type is the topic (older events).
ALTER TABLE outbox_event ADD COLUMN topic VARCHAR(128);

-- Kafka may deliver an event twice. Its ID is saved with its effect, so the second time does nothing.
CREATE TABLE processed_event (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Copy of what identity-service publishes about providers. identity-service stays the owner.
CREATE TABLE provider_copy (
    provider_id   UUID PRIMARY KEY,
    business_name VARCHAR(255) NOT NULL,
    status        VARCHAR(32)  NOT NULL,
    version       BIGINT       NOT NULL
);

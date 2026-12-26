-- The share of the site, as it was when the booking was made.
ALTER TABLE payment ADD COLUMN commission_percent INTEGER NOT NULL DEFAULT 15 CHECK (commission_percent BETWEEN 0 AND 100);
ALTER TABLE payment ALTER COLUMN commission_percent DROP DEFAULT;

ALTER TABLE refund
    -- The payment company can only return everything: finance sends this part another way.
    ADD COLUMN by_hand BOOLEAN NOT NULL DEFAULT false,
    ADD CONSTRAINT ck_refund_amount CHECK (amount > 0);

CREATE TABLE provider_copy (
    provider_id   UUID PRIMARY KEY,
    business_name VARCHAR(255) NOT NULL,
    version       BIGINT       NOT NULL
);

CREATE TABLE processed_event (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- What each provider earned and was paid. The balance is the sum. Rows can be added, never changed or removed.
CREATE TABLE ledger_entry (
    id          UUID PRIMARY KEY,
    sequence    BIGINT GENERATED ALWAYS AS IDENTITY UNIQUE,
    provider_id UUID         NOT NULL,
    type        VARCHAR(16)  NOT NULL,
    amount      BIGINT       NOT NULL,
    currency    VARCHAR(3)   NOT NULL CHECK (currency = 'TND'),
    booking_id  UUID,
    schedule_id UUID,
    activity_at TIMESTAMPTZ,
    percent     INTEGER,
    note        VARCHAR(500),
    request_key VARCHAR(100),
    reverses    UUID REFERENCES ledger_entry (id),
    occurred_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_ledger_entry CHECK (
        type = 'GROSS' AND amount > 0 AND booking_id IS NOT NULL
        OR type IN ('REFUND', 'COMMISSION') AND amount < 0 AND booking_id IS NOT NULL
        OR type = 'PAYOUT' AND amount < 0 AND note IS NOT NULL AND request_key IS NOT NULL
        OR type = 'PAYOUT_REVERSED' AND amount > 0 AND note IS NOT NULL AND reverses IS NOT NULL),
    CONSTRAINT uk_ledger_booking UNIQUE (booking_id, type),
    CONSTRAINT uk_ledger_request UNIQUE (provider_id, request_key),
    CONSTRAINT uk_ledger_reverses UNIQUE (reverses)
);

CREATE INDEX idx_ledger_provider ON ledger_entry (provider_id, sequence);

CREATE FUNCTION refuse_ledger_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'ledger_entry is append-only';
END;
$$;

CREATE TRIGGER ledger_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON ledger_entry
    FOR EACH STATEMENT EXECUTE FUNCTION refuse_ledger_change();

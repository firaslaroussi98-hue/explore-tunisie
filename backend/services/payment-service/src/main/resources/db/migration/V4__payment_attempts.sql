-- A payment can be tried several times. Each attempt keeps its own reference, link and state.
ALTER TABLE payment_attempt
    ADD COLUMN checkout_url    VARCHAR(1024),
    ADD COLUMN expires_at      TIMESTAMPTZ,
    ADD COLUMN updated_at      TIMESTAMPTZ,
    -- When to ask the provider again. Empty: nothing left to ask.
    ADD COLUMN next_check_at   TIMESTAMPTZ,
    ADD COLUMN last_checked_at TIMESTAMPTZ,
    ADD COLUMN checks          INTEGER NOT NULL DEFAULT 0,
    -- Finance staff must look at it.
    ADD COLUMN attention_since TIMESTAMPTZ,
    ADD COLUMN version         BIGINT  NOT NULL DEFAULT 0;

UPDATE payment_attempt a
   SET updated_at    = a.created_at,
       expires_at    = COALESCE(p.expires_at, a.created_at),
       checkout_url  = CASE WHEN a.provider_reference = p.provider_reference THEN p.checkout_url END,
       status        = CASE WHEN a.status = 'FAILED' THEN 'FAILED'
                            WHEN a.provider_reference = p.provider_reference AND p.status IN ('SUCCEEDED', 'FAILED') THEN p.status
                            ELSE 'REDIRECTED' END,
       next_check_at = CASE WHEN a.status = 'FAILED'
                              OR a.provider_reference = p.provider_reference AND p.status IN ('SUCCEEDED', 'FAILED') THEN NULL
                            ELSE now() END
  FROM payment p
 WHERE p.id = a.payment_id;

ALTER TABLE payment_attempt
    ALTER COLUMN expires_at SET NOT NULL,
    ALTER COLUMN updated_at SET NOT NULL,
    ADD CONSTRAINT ck_attempt_status CHECK (status IN ('CREATED', 'REDIRECTED', 'SUCCEEDED', 'FAILED', 'EXPIRED', 'UNKNOWN')),
    ADD CONSTRAINT uk_attempt_reference UNIQUE (provider, provider_reference);
CREATE INDEX idx_attempt_next_check ON payment_attempt (next_check_at) WHERE next_check_at IS NOT NULL;
CREATE INDEX idx_attempt_attention ON payment_attempt (attention_since) WHERE attention_since IS NOT NULL;

ALTER TABLE payment ADD COLUMN succeeded_attempt_id UUID REFERENCES payment_attempt (id);
UPDATE payment p SET succeeded_attempt_id = a.id
  FROM payment_attempt a WHERE a.payment_id = p.id AND a.status = 'SUCCEEDED';
-- One failed attempt no longer ends a payment; the time limit does.
UPDATE payment SET status = 'PENDING' WHERE status = 'FAILED';
ALTER TABLE payment
    DROP COLUMN provider,
    DROP COLUMN provider_reference,
    DROP COLUMN checkout_url,
    DROP COLUMN idempotency_key,
    ADD CONSTRAINT ck_payment_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'EXPIRED', 'CANCELLED')),
    ADD CONSTRAINT ck_payment_succeeded CHECK ((status = 'SUCCEEDED') = (succeeded_attempt_id IS NOT NULL));

-- The money of one attempt goes back once at most, whatever asked for it.
ALTER TABLE refund ADD COLUMN attempt_id UUID REFERENCES payment_attempt (id);
UPDATE refund r
   SET attempt_id = p.succeeded_attempt_id,
       reason     = CASE WHEN r.requested_by = 'system:booking.refund-required' THEN 'LATE_PAYMENT' ELSE 'BOOKING_CANCELLED' END,
       -- Until now also set when the company refused.
       completed_at = CASE WHEN r.status = 'COMPLETED' THEN r.completed_at END,
       -- Sent before, and nobody knows whether it arrived.
       status     = CASE WHEN r.status = 'PROCESSING' THEN 'MANUAL_REQUIRED' ELSE r.status END
  FROM payment p WHERE p.id = r.payment_id;
ALTER TABLE refund
    ALTER COLUMN attempt_id SET NOT NULL,
    ALTER COLUMN reason SET NOT NULL,
    DROP COLUMN requested_by,
    DROP COLUMN idempotency_key,
    ADD CONSTRAINT uk_refund_attempt UNIQUE (attempt_id),
    ADD CONSTRAINT ck_refund_status CHECK (status IN ('REQUESTED', 'PROCESSING', 'COMPLETED', 'FAILED', 'MANUAL_REQUIRED'));

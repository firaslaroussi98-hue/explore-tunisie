-- The rules a traveler agreed to, as numbers: "72h:100 24h:50" is all of it until 72 hours before the start, then half
-- until 24 hours before, then nothing.
ALTER TABLE booking ADD COLUMN cancellation_terms VARCHAR(100);
UPDATE booking
   SET cancellation_terms = CASE cancellation_policy
           WHEN 'FLEXIBLE' THEN '24h:100'
           WHEN 'MODERATE' THEN '72h:100 24h:50'
           WHEN 'STRICT' THEN '168h:50'
           -- Nobody showed these travelers any rule.
           ELSE '0h:100' END;
ALTER TABLE booking ALTER COLUMN cancellation_terms SET NOT NULL;

ALTER TABLE booking_cancellation
    ADD COLUMN cancelled_by  VARCHAR(16),
    ADD COLUMN refund_amount BIGINT CHECK (refund_amount >= 0);
-- Until now only unpaid bookings could be cancelled, so there is no amount.
UPDATE booking_cancellation c
   SET cancelled_by = CASE WHEN c.requested_by = b.customer_id::text THEN 'TRAVELER' ELSE 'PROVIDER' END
  FROM booking b WHERE b.id = c.booking_id;
ALTER TABLE booking_cancellation
    ALTER COLUMN cancelled_by SET NOT NULL,
    ADD CONSTRAINT ck_cancelled_by CHECK (cancelled_by IN ('TRAVELER', 'PROVIDER', 'SUPPORT'));

-- What staff did. Rows can be added, never changed or removed.
CREATE TABLE audit_log (
    id             UUID PRIMARY KEY,
    occurred_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    actor_id       UUID         NOT NULL,
    action         VARCHAR(64)  NOT NULL,
    target_type    VARCHAR(64)  NOT NULL,
    target_id      VARCHAR(64)  NOT NULL,
    detail         TEXT,
    correlation_id VARCHAR(64)
);

CREATE INDEX idx_audit_log_target ON audit_log (target_type, target_id, occurred_at);
CREATE INDEX idx_audit_log_time ON audit_log (occurred_at);

CREATE FUNCTION refuse_audit_log_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'audit_log is append-only';
END;
$$;

CREATE TRIGGER audit_log_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON audit_log
    FOR EACH STATEMENT EXECUTE FUNCTION refuse_audit_log_change();

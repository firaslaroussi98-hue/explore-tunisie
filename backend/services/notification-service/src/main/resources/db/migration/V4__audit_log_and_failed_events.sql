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

-- Events that this service could not handle, with everything that is needed to handle them again.
CREATE TABLE failed_event (
    id        UUID PRIMARY KEY,
    topic     VARCHAR(255) NOT NULL,
    event_key TEXT,
    payload   TEXT         NOT NULL,
    error     VARCHAR(1000) NOT NULL,
    attempts  INTEGER      NOT NULL DEFAULT 1,
    status    VARCHAR(16)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'HANDLED', 'GIVEN_UP')),
    failed_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    closed_at TIMESTAMPTZ,
    CONSTRAINT closed_when_decided CHECK ((status = 'OPEN') = (closed_at IS NULL))
);

CREATE INDEX idx_failed_event_open ON failed_event (failed_at) WHERE status = 'OPEN';

-- For the page of failed emails.
CREATE INDEX idx_notification_failed ON notification (created_at DESC) WHERE channel = 'EMAIL' AND status = 'FAILED';

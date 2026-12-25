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

-- Notification service schema (notification_db)

CREATE TABLE notification (
    id                UUID PRIMARY KEY,
    recipient_id      UUID          NOT NULL,
    type              VARCHAR(32)   NOT NULL,
    channel           VARCHAR(16)   NOT NULL,
    subject           VARCHAR(255)  NOT NULL,
    body              TEXT          NOT NULL,
    status            VARCHAR(16)   NOT NULL,
    sent_at           TIMESTAMPTZ,
    failure_reason    VARCHAR(512),
    retry_count       INTEGER       NOT NULL DEFAULT 0,
    next_retry_at     TIMESTAMPTZ,
    read_at           TIMESTAMPTZ,
    created_at        TIMESTAMPTZ   NOT NULL,
    updated_at        TIMESTAMPTZ   NOT NULL,
    CONSTRAINT notification_retry_count_positive CHECK (retry_count >= 0)
);

CREATE INDEX idx_notification_recipient ON notification (recipient_id, created_at DESC);
CREATE INDEX idx_notification_status ON notification (status) WHERE status IN ('PENDING', 'RETRYING');
CREATE INDEX idx_notification_retry ON notification (status, next_retry_at)
    WHERE status IN ('PENDING', 'RETRYING') AND next_retry_at IS NOT NULL;
CREATE INDEX idx_notification_cleanup ON notification (created_at);

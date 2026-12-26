-- A message keeps what happened instead of an English text. The page writes it in the language it is read in;
-- subject and body are the email as it was sent.
ALTER TABLE notification
    ADD COLUMN audience   VARCHAR(16) NOT NULL DEFAULT 'TRAVELER' CHECK (audience IN ('TRAVELER', 'PROVIDER')),
    ADD COLUMN language   VARCHAR(2) CHECK (language IN ('fr', 'ar', 'en')),
    ADD COLUMN details    JSONB       NOT NULL DEFAULT '{}',
    ADD COLUMN send_until TIMESTAMPTZ,
    ALTER COLUMN subject DROP NOT NULL,
    ALTER COLUMN body DROP NOT NULL;
ALTER TABLE notification
    ALTER COLUMN audience DROP DEFAULT,
    ALTER COLUMN details DROP DEFAULT;

-- No email could be sent until now. Old news is not sent late; the message stays on the site.
UPDATE notification SET status = 'SKIPPED', next_retry_at = NULL
 WHERE channel = 'EMAIL' AND status IN ('PENDING', 'RETRYING');
UPDATE notification SET status = 'SENT', sent_at = created_at WHERE channel = 'IN_APP' AND status <> 'SENT';

DROP INDEX idx_notification_retry;
DROP INDEX idx_notification_status;
CREATE INDEX idx_notification_waiting ON notification (COALESCE(next_retry_at, created_at))
    WHERE status IN ('PENDING', 'RETRYING');
CREATE INDEX idx_notification_unread ON notification (recipient_id, audience)
    WHERE channel = 'IN_APP' AND read_at IS NULL;

-- Copies from the events of the other services, never edited here. No name, phone or address.
CREATE TABLE booking_copy (
    booking_id     UUID PRIMARY KEY,
    version        BIGINT       NOT NULL,
    customer_id    UUID         NOT NULL,
    provider_id    UUID         NOT NULL,
    schedule_id    UUID         NOT NULL,
    activity_title VARCHAR(255),
    language       VARCHAR(2),
    start_at       TIMESTAMPTZ  NOT NULL,
    participants   INTEGER      NOT NULL,
    status         VARCHAR(32)  NOT NULL,
    -- Empty when no reminder is due any more.
    remind_at      TIMESTAMPTZ
);
CREATE INDEX idx_booking_copy_remind ON booking_copy (remind_at) WHERE remind_at IS NOT NULL;
CREATE INDEX idx_booking_copy_start ON booking_copy (start_at);

CREATE TABLE provider_copy (
    provider_id UUID PRIMARY KEY,
    version     BIGINT NOT NULL,
    user_id     UUID   NOT NULL
);

-- What a review needs to know about the outing, copied from the booking event. Empty for bookings completed before
-- this change: they cannot be reviewed, because nobody knows when their 30 days end.
ALTER TABLE completed_booking
    ADD COLUMN provider_id    UUID,
    ADD COLUMN activity_title VARCHAR(255),
    ADD COLUMN start_at       TIMESTAMPTZ,
    ADD COLUMN end_at         TIMESTAMPTZ;

-- A deleted review keeps its row without its words and rating, so that its booking cannot be reviewed again.
ALTER TABLE review
    ALTER COLUMN rating DROP NOT NULL,
    ADD COLUMN provider_id    UUID,
    ADD COLUMN activity_title VARCHAR(255),
    ADD COLUMN outing_at      TIMESTAMPTZ,
    ADD COLUMN reply_text     VARCHAR(2000),
    ADD COLUMN reply_status   VARCHAR(16) CHECK (reply_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    ADD COLUMN reply_notes    VARCHAR(500),
    ADD COLUMN replied_at     TIMESTAMPTZ,
    ADD CONSTRAINT review_status_known CHECK (moderation_status IN ('PENDING', 'APPROVED', 'REJECTED', 'DELETED')),
    ADD CONSTRAINT review_deleted_is_empty CHECK
        (CASE WHEN moderation_status = 'DELETED' THEN rating IS NULL AND comment IS NULL AND reply_text IS NULL
              ELSE rating IS NOT NULL END),
    ADD CONSTRAINT review_reply_complete CHECK ((reply_text IS NULL) = (reply_status IS NULL));

CREATE INDEX idx_review_provider ON review (provider_id, moderation_status, created_at);
CREATE INDEX idx_review_reply_waiting ON review (replied_at) WHERE reply_status = 'PENDING';

ALTER TABLE review_report
    ADD COLUMN target VARCHAR(8)  NOT NULL DEFAULT 'REVIEW' CHECK (target IN ('REVIEW', 'REPLY')),
    ADD COLUMN status VARCHAR(8)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'KEPT', 'REMOVED'));
ALTER TABLE review_report ALTER COLUMN target DROP DEFAULT, ALTER COLUMN status DROP DEFAULT;

-- One person reports the same thing once. Two requests at the same moment could store it twice: the first one stays.
DELETE FROM review_report later USING review_report first
 WHERE later.review_id = first.review_id AND later.reporter_id = first.reporter_id
   AND (later.created_at, later.id) > (first.created_at, first.id);
DROP INDEX idx_review_report_reporter_review;
CREATE UNIQUE INDEX uq_review_report ON review_report (review_id, reporter_id, target);
CREATE INDEX idx_review_report_open ON review_report (review_id) WHERE status = 'OPEN';

-- Kafka may deliver an event twice. Its ID is saved with its effect, so the second time does nothing.
CREATE TABLE processed_event (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

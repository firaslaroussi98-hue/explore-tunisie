-- A review that its author takes back, or whose author closes the account, goes to the archive with its words. It can be
-- restored until they are erased (ADR-0026). Meanwhile its status is DELETED, as before, so no list shows it.
ALTER TABLE review
    ADD COLUMN valid_to      TIMESTAMPTZ,
    ADD COLUMN ended_by      VARCHAR(8) CHECK (ended_by IN ('AUTHOR', 'ACCOUNT')),
    ADD COLUMN status_before VARCHAR(32) CHECK (status_before IN ('PENDING', 'APPROVED', 'REJECTED')),
    ADD COLUMN erased_at     TIMESTAMPTZ,
    DROP CONSTRAINT review_deleted_is_empty;

-- The words of these are gone already.
UPDATE review SET valid_to = updated_at, ended_by = 'AUTHOR', erased_at = updated_at WHERE moderation_status = 'DELETED';

ALTER TABLE review
    ADD CONSTRAINT review_ended CHECK
        ((moderation_status = 'DELETED') = (valid_to IS NOT NULL) AND (valid_to IS NULL) = (ended_by IS NULL)
            AND (status_before IS NOT NULL) = (valid_to IS NOT NULL AND erased_at IS NULL)),
    ADD CONSTRAINT review_erased_is_empty CHECK
        (CASE WHEN erased_at IS NULL THEN rating IS NOT NULL
              ELSE valid_to IS NOT NULL AND rating IS NULL AND comment IS NULL AND moderation_notes IS NULL
                   AND reply_text IS NULL AND reply_notes IS NULL END);
CREATE INDEX idx_review_ended ON review (valid_to DESC) WHERE valid_to IS NOT NULL;

-- Who wrote a report is forgotten with the account; what it says stays.
ALTER TABLE review_report ALTER COLUMN reporter_id DROP NOT NULL;
CREATE INDEX idx_review_report_reporter ON review_report (reporter_id);

-- Whose account is closed. identity-service decides; this is a copy.
CREATE TABLE account_closure (
    user_id UUID PRIMARY KEY,
    closed  BOOLEAN NOT NULL,
    version BIGINT  NOT NULL
);

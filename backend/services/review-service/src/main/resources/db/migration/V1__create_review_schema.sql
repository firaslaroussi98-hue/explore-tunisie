-- Review aggregate table
CREATE TABLE review (
    id UUID PRIMARY KEY,
    booking_id UUID NOT NULL UNIQUE,
    activity_id UUID NOT NULL,
    user_id UUID NOT NULL,
    rating INTEGER NOT NULL CHECK (rating >= 1 AND rating <= 5),
    comment VARCHAR(2000),
    moderation_status VARCHAR(32) NOT NULL,
    moderation_notes VARCHAR(500),
    moderated_by UUID,
    moderated_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_review_activity_id_status ON review(activity_id, moderation_status);
CREATE INDEX idx_review_user_id ON review(user_id);
CREATE INDEX idx_review_moderation_status ON review(moderation_status);
CREATE INDEX idx_review_created_at ON review(created_at DESC);

-- Completed bookings, copied from booking events: the only bookings that can be reviewed
CREATE TABLE completed_booking (
    booking_id  UUID PRIMARY KEY,
    activity_id UUID NOT NULL,
    customer_id UUID NOT NULL
);

-- Review report table
CREATE TABLE review_report (
    id UUID PRIMARY KEY,
    review_id UUID NOT NULL REFERENCES review(id),
    reporter_id UUID NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_review_report_review_id ON review_report(review_id);
CREATE INDEX idx_review_report_reporter_review ON review_report(reporter_id, review_id);

-- Outbox table for transactional messaging
CREATE TABLE outbox_event (
    id             UUID PRIMARY KEY,
    sequence       BIGINT GENERATED ALWAYS AS IDENTITY,
    aggregate_type VARCHAR(64)  NOT NULL,
    aggregate_id   VARCHAR(64)  NOT NULL,
    event_type     VARCHAR(128) NOT NULL,
    payload        TEXT         NOT NULL,
    correlation_id VARCHAR(64),
    occurred_at    TIMESTAMPTZ  NOT NULL,
    published_at   TIMESTAMPTZ,
    attempts       INTEGER      NOT NULL DEFAULT 0,
    last_error     TEXT
);

CREATE INDEX idx_outbox_unpublished ON outbox_event (sequence) WHERE published_at IS NULL;

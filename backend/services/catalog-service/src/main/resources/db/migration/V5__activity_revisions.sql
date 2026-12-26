-- What travelers see and what a provider is changing are now two things. An activity points at the version
-- staff approved; a change is written to an open revision until staff approve it in turn.

CREATE TABLE activity_revision (
    id              UUID PRIMARY KEY,
    activity_id     UUID        NOT NULL REFERENCES activity (id) ON DELETE CASCADE,
    status          VARCHAR(16) NOT NULL CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'REJECTED', 'APPROVED')),
    content         JSONB       NOT NULL,
    decision_reason TEXT,
    created_at      TIMESTAMPTZ NOT NULL,
    submitted_at    TIMESTAMPTZ,
    decided_at      TIMESTAMPTZ
);

-- At most one change at a time. Approved ones stay as the record of what was public.
CREATE UNIQUE INDEX activity_revision_one_open ON activity_revision (activity_id) WHERE status <> 'APPROVED';
CREATE INDEX idx_activity_revision_queue ON activity_revision (submitted_at) WHERE status = 'PENDING_REVIEW';

ALTER TABLE activity
    ADD COLUMN live_revision_id UUID REFERENCES activity_revision (id),
    -- Titles, summaries and descriptions in every language, for the search.
    ADD COLUMN search_text TEXT NOT NULL DEFAULT '';

-- The site charges in dinars only. A public price in another currency needs a person to correct it first.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM activity WHERE status IN ('PUBLISHED', 'SUSPENDED') AND price_currency <> 'TND') THEN
        RAISE EXCEPTION 'A published activity has a price that is not in TND; correct it before this migration';
    END IF;
END $$;

-- What was waiting becomes a draft: it has no photo yet, and staff only read complete versions.
-- Existing texts had no language: Arabic letters mean Arabic, the rest is taken as French.
INSERT INTO activity_revision (id, activity_id, status, content, decision_reason, created_at, decided_at)
SELECT gen_random_uuid(), a.id,
       CASE WHEN a.status IN ('PUBLISHED', 'SUSPENDED') OR (a.status = 'ARCHIVED' AND a.published_at IS NOT NULL)
                THEN 'APPROVED'
            WHEN a.status IN ('ARCHIVED', 'PENDING_REVIEW') THEN 'DRAFT'
            ELSE a.status END,
       jsonb_strip_nulls(jsonb_build_object(
           'categoryId', a.category_id,
           'destinationId', a.destination_id,
           'durationMinutes', NULLIF(a.duration_minutes, 0),
           'minParticipants', NULLIF(a.min_participants, 0),
           'maxParticipants', NULLIF(a.max_participants, 0),
           'priceAmount', CASE WHEN a.price_currency = 'TND' THEN NULLIF(a.price_amount, 0) END,
           'latitude', CASE WHEN a.longitude IS NOT NULL THEN a.latitude END,
           'longitude', CASE WHEN a.latitude IS NOT NULL THEN a.longitude END,
           'cancellationPolicy', CASE WHEN a.cancellation_policy_code IN ('FLEXIBLE', 'MODERATE', 'STRICT')
                                          THEN a.cancellation_policy_code END,
           'languages', (SELECT coalesce(jsonb_agg(l.language), '[]') FROM activity_language l
                          WHERE l.activity_id = a.id),
           'tags', (SELECT coalesce(jsonb_agg(t.tag), '[]') FROM activity_tag t WHERE t.activity_id = a.id),
           'originalLanguage', t.language,
           'texts', jsonb_build_object(t.language, jsonb_build_object(
               'title', a.title, 'summary', a.summary, 'description', a.description,
               'meetingPoint', a.meeting_point, 'included', a.included_items, 'excluded', a.excluded_items,
               'requirements', a.requirements)),
           'photos', '[]'::jsonb)),
       CASE WHEN a.status = 'REJECTED' THEN (SELECT h.reason FROM activity_status_history h
            WHERE h.activity_id = a.id AND h.to_status = 'REJECTED' ORDER BY h.changed_at DESC LIMIT 1) END,
       a.created_at,
       CASE WHEN a.status IN ('PUBLISHED', 'SUSPENDED', 'REJECTED') THEN a.updated_at END
  FROM activity a
 CROSS JOIN LATERAL (SELECT CASE WHEN coalesce(a.title, a.description, '') ~ '[\u0600-\u06FF]'
                                     THEN 'AR' ELSE 'FR' END AS language) t;

UPDATE activity SET status = 'DRAFT' WHERE status = 'PENDING_REVIEW';

UPDATE activity a
   SET live_revision_id = r.id,
       search_text = concat_ws(E'\n', a.title, a.summary, a.description)
  FROM activity_revision r
 WHERE r.activity_id = a.id AND r.status = 'APPROVED';

-- Only what was once approved must be complete here; a first version under review is in its revision.
ALTER TABLE activity DROP CONSTRAINT activity_complete_check;
ALTER TABLE activity ADD CONSTRAINT activity_complete_check CHECK (status NOT IN ('PUBLISHED', 'SUSPENDED')
    OR (live_revision_id IS NOT NULL AND title IS NOT NULL AND price_amount > 0 AND price_currency IS NOT NULL
        AND duration_minutes > 0 AND min_participants > 0));

-- A change to a published activity does not change its status, so the history also says what happened.
ALTER TABLE activity_status_history ADD COLUMN action VARCHAR(16);
UPDATE activity_status_history
   SET action = CASE to_status WHEN 'PENDING_REVIEW' THEN 'SUBMITTED' WHEN 'PUBLISHED' THEN 'APPROVED'
                               WHEN 'DRAFT' THEN 'CREATED' ELSE to_status END;
ALTER TABLE activity_status_history ALTER COLUMN action SET NOT NULL;

-- Nothing could be uploaded before, so these rows named files that never existed.
DROP TABLE activity_media;

CREATE TABLE activity_photo (
    id             UUID PRIMARY KEY,
    activity_id    UUID         NOT NULL REFERENCES activity (id),
    status         VARCHAR(16)  NOT NULL CHECK (status IN ('AWAITING_UPLOAD', 'CHECKING', 'READY', 'DELETING')),
    upload_key     VARCHAR(128) NOT NULL UNIQUE,
    object_key     VARCHAR(128) NOT NULL UNIQUE,
    content_type   VARCHAR(64)  NOT NULL,
    size_bytes     BIGINT       NOT NULL,
    upload_removed BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ  NOT NULL,
    version        BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_activity_photo_activity ON activity_photo (activity_id);
CREATE INDEX idx_activity_photo_cleanup ON activity_photo (created_at);

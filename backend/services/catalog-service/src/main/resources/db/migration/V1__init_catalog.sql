-- Catalog service schema (catalog_db). Owned exclusively by catalog-service.
-- Amounts are integers in minor units (1 TND = 1000 millimes).

CREATE TABLE category (
    id          UUID PRIMARY KEY,
    code        VARCHAR(64)  NOT NULL UNIQUE,
    name_en     VARCHAR(255) NOT NULL,
    name_fr     VARCHAR(255) NOT NULL,
    name_ar     VARCHAR(255) NOT NULL,
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE destination (
    id            UUID PRIMARY KEY,
    slug          VARCHAR(96)  NOT NULL UNIQUE,
    name_en       VARCHAR(255) NOT NULL,
    name_fr       VARCHAR(255) NOT NULL,
    name_ar       VARCHAR(255) NOT NULL,
    summary_en    TEXT         NOT NULL,
    summary_fr    TEXT         NOT NULL,
    summary_ar    TEXT         NOT NULL,
    country_code  VARCHAR(2)   NOT NULL,
    region        VARCHAR(128),
    latitude      NUMERIC(9, 6),
    longitude     NUMERIC(9, 6),
    active        BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE activity (
    id                        UUID PRIMARY KEY,
    provider_id               UUID          NOT NULL,
    slug                      VARCHAR(96)   NOT NULL UNIQUE,
    title                     VARCHAR(255),
    summary                   VARCHAR(512),
    description               TEXT,
    category_id               UUID          NOT NULL REFERENCES category (id),
    destination_id            UUID          NOT NULL REFERENCES destination (id),
    status                    VARCHAR(32)   NOT NULL,
    duration_minutes          INTEGER       NOT NULL,
    min_participants          INTEGER       NOT NULL,
    max_participants          INTEGER       NOT NULL,
    price_amount              BIGINT NOT NULL,
    price_currency            VARCHAR(3),
    meeting_point             VARCHAR(512),
    latitude                  NUMERIC(9, 6),
    longitude                 NUMERIC(9, 6),
    cancellation_policy_code  VARCHAR(64),
    included_items            TEXT,
    excluded_items            TEXT,
    requirements              TEXT,
    created_at                TIMESTAMPTZ   NOT NULL,
    updated_at                TIMESTAMPTZ   NOT NULL,
    published_at              TIMESTAMPTZ,
    version                   BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT activity_participants_check CHECK (max_participants >= min_participants),
    CONSTRAINT activity_price_check CHECK (price_amount >= 0),
    -- A draft may be incomplete. Everything a traveler or a moderator sees may not.
    CONSTRAINT activity_complete_check CHECK (status IN ('DRAFT', 'ARCHIVED')
        OR (title IS NOT NULL AND price_amount > 0 AND price_currency IS NOT NULL
            AND duration_minutes > 0 AND min_participants > 0))
);

CREATE INDEX idx_activity_status ON activity (status);
CREATE INDEX idx_activity_category ON activity (category_id);
CREATE INDEX idx_activity_destination ON activity (destination_id);
CREATE INDEX idx_activity_provider ON activity (provider_id);
CREATE INDEX idx_activity_published_at ON activity (published_at DESC);

CREATE TABLE activity_language (
    activity_id UUID        NOT NULL REFERENCES activity (id) ON DELETE CASCADE,
    language    VARCHAR(8)  NOT NULL,
    PRIMARY KEY (activity_id, language)
);

CREATE TABLE activity_tag (
    activity_id UUID        NOT NULL REFERENCES activity (id) ON DELETE CASCADE,
    tag         VARCHAR(64) NOT NULL,
    PRIMARY KEY (activity_id, tag)
);

CREATE TABLE activity_media (
    id          UUID PRIMARY KEY,
    activity_id UUID         NOT NULL REFERENCES activity (id) ON DELETE CASCADE,
    object_key  VARCHAR(512) NOT NULL UNIQUE,
    media_type  VARCHAR(16)  NOT NULL,
    mime_type   VARCHAR(128) NOT NULL,
    size_bytes  BIGINT,
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    visibility  VARCHAR(16)  NOT NULL DEFAULT 'PUBLIC',
    created_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_activity_media_activity ON activity_media (activity_id, sort_order);

CREATE TABLE activity_status_history (
    id          UUID PRIMARY KEY,
    activity_id UUID        NOT NULL REFERENCES activity (id) ON DELETE CASCADE,
    from_status VARCHAR(32),
    to_status   VARCHAR(32) NOT NULL,
    changed_by  VARCHAR(128),
    reason      VARCHAR(512),
    changed_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_activity_history_activity ON activity_status_history (activity_id, changed_at);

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

-- Photos of a destination that administrators add on a page (ADR-0028). With what their licence asks to show.
CREATE TABLE destination_photo (
    id             UUID PRIMARY KEY,
    destination_id UUID          NOT NULL REFERENCES destination (id),
    status         VARCHAR(16)   NOT NULL CHECK (status IN ('AWAITING_UPLOAD', 'CHECKING', 'READY', 'DELETING')),
    upload_key     VARCHAR(128)  NOT NULL UNIQUE,
    object_key     VARCHAR(128)  NOT NULL UNIQUE,
    content_type   VARCHAR(64)   NOT NULL,
    size_bytes     BIGINT        NOT NULL,
    upload_removed BOOLEAN       NOT NULL DEFAULT FALSE,
    alt_fr         VARCHAR(250)  NOT NULL,
    alt_ar         VARCHAR(250)  NOT NULL,
    alt_en         VARCHAR(250)  NOT NULL,
    author         VARCHAR(200)  NOT NULL,
    licence        VARCHAR(100)  NOT NULL,
    licence_url    VARCHAR(500),
    source_url     VARCHAR(500),
    sort_order     INTEGER       NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL,
    -- Since when it is not shown any more. Empty: it is shown.
    valid_to       TIMESTAMPTZ,
    version        BIGINT        NOT NULL DEFAULT 0
);
CREATE INDEX idx_destination_photo_destination ON destination_photo (destination_id, sort_order);
CREATE INDEX idx_destination_photo_cleanup ON destination_photo (created_at) WHERE NOT upload_removed OR status <> 'READY';

CREATE TRIGGER destination_photo_history AFTER UPDATE OR DELETE ON destination_photo
    FOR EACH ROW EXECUTE FUNCTION keep_history('id', 'author');

-- A person applies with a business profile and private documents; staff decide.
-- Replaces provider_verification, which trusted a file name, type and size sent by the browser.
DROP TABLE provider_verification;

ALTER TABLE provider_profile RENAME COLUMN siren_number TO registration_number;
ALTER TABLE provider_profile ALTER COLUMN registration_number TYPE VARCHAR(40);
ALTER TABLE provider_profile
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'APPLICANT'
        CHECK (status IN ('APPLICANT', 'ACTIVE', 'SUSPENDED')),
    -- Keycloak does not yet reflect the status: the role must still be given or taken away.
    ADD COLUMN access_pending BOOLEAN NOT NULL DEFAULT false;
CREATE INDEX idx_provider_profile_access_pending ON provider_profile (updated_at) WHERE access_pending;

CREATE TABLE provider_application (
    id                    UUID PRIMARY KEY,
    provider_profile_id   UUID        NOT NULL REFERENCES provider_profile (id),
    status                VARCHAR(32) NOT NULL
        CHECK (status IN ('DRAFT', 'SUBMITTED', 'CHANGES_REQUESTED', 'APPROVED', 'REJECTED')),
    offers_sea_activities BOOLEAN     NOT NULL,
    submitted_at          TIMESTAMPTZ,
    decided_at            TIMESTAMPTZ,
    -- Shown to the applicant.
    decision_reason       VARCHAR(2000),
    created_at            TIMESTAMPTZ NOT NULL,
    updated_at            TIMESTAMPTZ NOT NULL,
    version               BIGINT      NOT NULL,
    CHECK (status NOT IN ('REJECTED', 'CHANGES_REQUESTED') OR decision_reason IS NOT NULL)
);
-- After a rejection somebody may apply again, but never twice at the same time.
CREATE UNIQUE INDEX uk_provider_application_open ON provider_application (provider_profile_id)
    WHERE status <> 'REJECTED';
CREATE INDEX idx_provider_application_queue ON provider_application (status, submitted_at);

CREATE TABLE provider_document (
    id             UUID PRIMARY KEY,
    application_id UUID         NOT NULL REFERENCES provider_application (id),
    type           VARCHAR(32)  NOT NULL
        CHECK (type IN ('IDENTITY', 'BUSINESS_REGISTRATION', 'SEA_PERMIT')),
    status         VARCHAR(32)  NOT NULL CHECK (status IN ('AWAITING_UPLOAD', 'CHECKING', 'READY', 'DELETING')),
    -- The applicant can write to upload_key for a few minutes, and never to object_key.
    upload_key     VARCHAR(100) NOT NULL UNIQUE,
    object_key     VARCHAR(100) NOT NULL UNIQUE,
    content_type   VARCHAR(100) NOT NULL,
    size_bytes     BIGINT       NOT NULL CHECK (size_bytes BETWEEN 1 AND 10485760),
    created_at     TIMESTAMPTZ  NOT NULL,
    version        BIGINT       NOT NULL
);
CREATE INDEX idx_provider_document_application ON provider_document (application_id);
CREATE INDEX idx_provider_document_unfinished ON provider_document (created_at) WHERE status <> 'READY';

-- A hotel that sends travelers to us (ADR-0031). The team checks it, and it gets a link.
CREATE TABLE partner_profile (
    id                  UUID PRIMARY KEY,
    user_profile_id     UUID         NOT NULL UNIQUE REFERENCES user_profile (id),
    name                VARCHAR(255) NOT NULL,
    contact_email       VARCHAR(255),
    phone               VARCHAR(20),
    address             VARCHAR(500),
    registration_number VARCHAR(40),
    status              VARCHAR(16)  NOT NULL CHECK (status IN ('SUBMITTED', 'REFUSED', 'ACTIVE', 'SUSPENDED', 'CLOSED')),
    -- In its link and QR code. Given once and never to another partner: printed codes live long.
    code                VARCHAR(8) UNIQUE,
    -- Why it was refused or suspended, for the partner.
    reason              VARCHAR(2000),
    submitted_at        TIMESTAMPTZ  NOT NULL,
    decided_at          TIMESTAMPTZ,
    -- The login server does not know the latest decision yet.
    access_pending      BOOLEAN      NOT NULL DEFAULT false,
    created_at          TIMESTAMPTZ  NOT NULL,
    updated_at          TIMESTAMPTZ  NOT NULL,
    version             BIGINT       NOT NULL,
    CONSTRAINT partner_has_a_code CHECK (status IN ('SUBMITTED', 'REFUSED') OR code IS NOT NULL)
);
CREATE INDEX idx_partner_profile_queue ON partner_profile (status, submitted_at);
CREATE INDEX idx_partner_profile_access_pending ON partner_profile (updated_at) WHERE access_pending;

CREATE TRIGGER partner_profile_history AFTER UPDATE OR DELETE ON partner_profile
    FOR EACH ROW EXECUTE FUNCTION keep_history('id', 'name', 'contact_email', 'phone', 'address', 'registration_number', 'reason');

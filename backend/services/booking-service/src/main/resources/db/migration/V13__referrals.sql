-- Which hotel brought a booking (ADR-0031). Its account is in identity-service; here is only what a booking needs.
CREATE TABLE partner_copy (
    partner_id UUID PRIMARY KEY,
    user_id    UUID        NOT NULL,
    -- Empty for a hotel that was refused.
    code       VARCHAR(8) UNIQUE,
    status     VARCHAR(16) NOT NULL,
    version    BIGINT      NOT NULL
);
-- identity-service asked and may close the account of this partner until then: new bookings count for nobody.
CREATE TABLE partner_pause (
    partner_id   UUID PRIMARY KEY,
    paused_until TIMESTAMPTZ NOT NULL
);

ALTER TABLE booking ADD COLUMN partner_id UUID;
CREATE INDEX idx_booking_partner ON booking (partner_id) WHERE partner_id IS NOT NULL;

-- A closed account ends on a date, can be restored for a year, and then loses its personal details (ADR-0026).
ALTER TABLE user_profile
    ADD COLUMN valid_from          TIMESTAMPTZ,
    ADD COLUMN valid_to            TIMESTAMPTZ,
    -- From here on it cannot be restored: the login may already be gone.
    ADD COLUMN erasure_started_at  TIMESTAMPTZ,
    ADD COLUMN erased_at           TIMESTAMPTZ,
    ALTER COLUMN email DROP NOT NULL,
    ALTER COLUMN language DROP NOT NULL,
    ALTER COLUMN language DROP DEFAULT;
UPDATE user_profile SET valid_from = created_at;
-- Nobody could choose a language until now: this was only the default.
UPDATE user_profile SET language = NULL WHERE language = 'EN';
ALTER TABLE user_profile
    ALTER COLUMN valid_from SET NOT NULL,
    ADD CONSTRAINT profile_ends_after_start CHECK (valid_to >= valid_from),
    ADD CONSTRAINT profile_erased_when_ended CHECK (erasure_started_at IS NULL OR valid_to IS NOT NULL),
    ADD CONSTRAINT profile_empty_when_erased CHECK
        (CASE WHEN erased_at IS NULL THEN email IS NOT NULL
              ELSE erasure_started_at IS NOT NULL AND email IS NULL AND first_name IS NULL AND last_name IS NULL END);
CREATE INDEX idx_user_profile_ended ON user_profile (valid_to DESC) WHERE valid_to IS NOT NULL;

ALTER TABLE provider_profile ALTER COLUMN contact_email DROP NOT NULL;

-- The login is open only when the account is neither blocked nor closed.
ALTER TABLE account_block ADD COLUMN closed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE account_block ALTER COLUMN blocked SET DEFAULT FALSE;

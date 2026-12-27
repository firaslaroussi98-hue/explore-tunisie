-- A provider who closes the account (ADR-0028).
ALTER TABLE provider_profile DROP CONSTRAINT provider_profile_status_check;
ALTER TABLE provider_profile ADD CONSTRAINT provider_profile_status_check
    CHECK (status IN ('APPLICANT', 'ACTIVE', 'SUSPENDED', 'CLOSED'));

-- A new name waits here until staff accept it. Until then travelers read the old one.
ALTER TABLE provider_profile
    ADD COLUMN proposed_name       VARCHAR(255),
    ADD COLUMN name_proposed_at    TIMESTAMPTZ,
    -- Of the last proposal, for the provider.
    ADD COLUMN name_refusal_reason VARCHAR(2000),
    ADD CONSTRAINT proposed_name_has_a_date CHECK ((proposed_name IS NULL) = (name_proposed_at IS NULL));
CREATE INDEX idx_provider_profile_proposed_name ON provider_profile (name_proposed_at) WHERE proposed_name IS NOT NULL;

DROP TRIGGER provider_profile_history ON provider_profile;
CREATE TRIGGER provider_profile_history AFTER UPDATE OR DELETE ON provider_profile
    FOR EACH ROW EXECUTE FUNCTION keep_history('id', 'business_name', 'contact_email', 'phone', 'address', 'registration_number',
        'description', 'proposed_name', 'name_refusal_reason');

-- The person was told that the documents of a draft nobody touches will be deleted.
ALTER TABLE provider_application ADD COLUMN reminded_at TIMESTAMPTZ;

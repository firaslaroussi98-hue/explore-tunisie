-- A provider sends a licence before selling trips with nights (ADR-0030). It is an application of its own.
ALTER TABLE provider_application ADD COLUMN purpose VARCHAR(16) NOT NULL DEFAULT 'BUSINESS' CHECK (purpose IN ('BUSINESS', 'STAYS'));
ALTER TABLE provider_application ALTER COLUMN purpose DROP DEFAULT;
DROP INDEX uk_provider_application_open;
CREATE UNIQUE INDEX uk_provider_application_open ON provider_application (provider_profile_id, purpose) WHERE status <> 'REJECTED';

ALTER TABLE provider_document DROP CONSTRAINT provider_document_type_check;
ALTER TABLE provider_document ADD CONSTRAINT provider_document_type_check
    CHECK (type IN ('IDENTITY', 'BUSINESS_REGISTRATION', 'SEA_PERMIT', 'TRAVEL_LICENCE'));

ALTER TABLE provider_profile ADD COLUMN stays_allowed BOOLEAN NOT NULL DEFAULT false;

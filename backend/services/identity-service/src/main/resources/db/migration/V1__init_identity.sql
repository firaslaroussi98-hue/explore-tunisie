-- Identity Service schema (identity_db)

-- user_profile: links Keycloak identities to application profiles
CREATE TABLE user_profile (
    id UUID PRIMARY KEY,
    keycloak_user_id UUID NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL UNIQUE,
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    language VARCHAR(5) NOT NULL DEFAULT 'EN',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL
);

CREATE INDEX idx_user_profile_keycloak_user_id ON user_profile(keycloak_user_id);
CREATE INDEX idx_user_profile_email ON user_profile(email);
CREATE INDEX idx_user_profile_created_at ON user_profile(created_at DESC);

-- provider_profile: business profile for activity providers
CREATE TABLE provider_profile (
    id UUID PRIMARY KEY,
    user_profile_id UUID NOT NULL UNIQUE REFERENCES user_profile(id) ON DELETE CASCADE,
    business_name VARCHAR(255) NOT NULL,
    contact_email VARCHAR(255) NOT NULL,
    phone VARCHAR(20),
    address VARCHAR(500),
    siren_number VARCHAR(20), -- French/Tunisian business registration number
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL
);

CREATE INDEX idx_provider_profile_user_profile_id ON provider_profile(user_profile_id);
CREATE INDEX idx_provider_profile_contact_email ON provider_profile(contact_email);
CREATE INDEX idx_provider_profile_created_at ON provider_profile(created_at DESC);

-- provider_verification: documents and status for provider verification
CREATE TABLE provider_verification (
    id UUID PRIMARY KEY,
    provider_profile_id UUID NOT NULL REFERENCES provider_profile(id) ON DELETE CASCADE,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'VERIFIED', 'REJECTED')),
    document_object_key VARCHAR(500) NOT NULL, -- MinIO object key (provider-documents bucket)
    document_mime_type VARCHAR(100) NOT NULL,
    document_size_bytes BIGINT NOT NULL CHECK (document_size_bytes > 0),
    submitted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    reviewer_comment TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT uk_provider_verification_active UNIQUE (provider_profile_id, status) WHERE status = 'PENDING'
);

CREATE INDEX idx_provider_verification_provider_profile_id ON provider_verification(provider_profile_id);
CREATE INDEX idx_provider_verification_status ON provider_verification(status);
CREATE INDEX idx_provider_verification_submitted_at ON provider_verification(submitted_at DESC);

-- outbox_event: transactional outbox for reliable event publishing
CREATE TABLE outbox_event (
    id UUID PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(128) NOT NULL,
    payload TEXT NOT NULL,
    correlation_id VARCHAR(64),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error TEXT
);

CREATE INDEX idx_outbox_event_published ON outbox_event(published_at, occurred_at) WHERE published_at IS NULL;
CREATE INDEX idx_outbox_event_aggregate ON outbox_event(aggregate_type, aggregate_id);
CREATE INDEX idx_outbox_event_event_type ON outbox_event(event_type);
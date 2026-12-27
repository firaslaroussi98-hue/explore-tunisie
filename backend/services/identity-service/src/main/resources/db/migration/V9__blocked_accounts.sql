-- The last decision about each account that was ever blocked. Keycloak follows it, see AccountBlockSync.
CREATE TABLE account_block (
    user_id    UUID PRIMARY KEY,
    blocked    BOOLEAN     NOT NULL,
    pending    BOOLEAN     NOT NULL DEFAULT TRUE,
    version    BIGINT      NOT NULL DEFAULT 0,
    decided_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_account_block_pending ON account_block (decided_at) WHERE pending;

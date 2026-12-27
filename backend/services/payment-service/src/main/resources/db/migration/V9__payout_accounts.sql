-- Where finance sends the money of a provider (ADR-0028). The name and the number are encrypted by the program: neither
-- a copy of the database nor its history shows them.
CREATE TABLE payout_account (
    provider_id UUID PRIMARY KEY,
    sealed      BYTEA       NOT NULL,
    last_digits VARCHAR(4)  NOT NULL,
    version     BIGINT      NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL
);

CREATE TRIGGER payout_account_history AFTER UPDATE OR DELETE ON payout_account
    FOR EACH ROW EXECUTE FUNCTION keep_history('provider_id', 'sealed', 'last_digits');

-- To which account a payout went. Empty for older ones, and when it was paid another way.
ALTER TABLE ledger_entry ADD COLUMN account_digits VARCHAR(4);

CREATE INDEX idx_ledger_time ON ledger_entry (provider_id, occurred_at, sequence);

-- What a hotel gets of our commission (ADR-0031), as it was when the booking was made. Nobody was brought by a hotel before.
ALTER TABLE payment ADD COLUMN partner_percent INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_payment_partner_percent CHECK (partner_percent BETWEEN 0 AND commission_percent);
ALTER TABLE payment ALTER COLUMN partner_percent DROP DEFAULT;

CREATE TABLE partner_copy (
    partner_id UUID PRIMARY KEY,
    name       VARCHAR(255) NOT NULL,
    version    BIGINT       NOT NULL
);

-- What each hotel earned and was paid. The balance is the sum. Rows can be added, never changed or removed.
CREATE TABLE partner_entry (
    id             UUID PRIMARY KEY,
    sequence       BIGINT GENERATED ALWAYS AS IDENTITY UNIQUE,
    partner_id     UUID         NOT NULL,
    type           VARCHAR(16)  NOT NULL,
    amount         BIGINT       NOT NULL,
    currency       VARCHAR(3)   NOT NULL CHECK (currency = 'TND'),
    booking_id     UUID UNIQUE,
    activity_id    UUID,
    activity_title VARCHAR(255),
    -- The first day of the month in Tunisia. A hotel must not learn the exact date, so it is not even here.
    activity_month DATE CHECK (extract(DAY FROM activity_month) = 1),
    percent        INTEGER,
    note           VARCHAR(500),
    account_digits VARCHAR(4),
    request_key    VARCHAR(100),
    reverses       UUID UNIQUE REFERENCES partner_entry (id),
    occurred_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_partner_entry CHECK (
        -- A share of less than a millime is a line of 0: the number of bookings must be right when the account is closed.
        type = 'SHARE' AND amount >= 0 AND booking_id IS NOT NULL AND activity_id IS NOT NULL AND activity_month IS NOT NULL AND percent IS NOT NULL
        OR type = 'PAYOUT' AND amount < 0 AND note IS NOT NULL AND request_key IS NOT NULL
        OR type = 'PAYOUT_REVERSED' AND amount > 0 AND note IS NOT NULL AND reverses IS NOT NULL),
    CONSTRAINT uk_partner_request UNIQUE (partner_id, request_key)
);

CREATE INDEX idx_partner_entry ON partner_entry (partner_id, sequence);

CREATE FUNCTION refuse_partner_entry_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'partner_entry is append-only';
END;
$$;

CREATE TRIGGER partner_entry_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON partner_entry
    FOR EACH STATEMENT EXECUTE FUNCTION refuse_partner_entry_change();

-- Like payout_account: the name and the number are encrypted by the program.
CREATE TABLE partner_payout_account (
    partner_id  UUID PRIMARY KEY,
    sealed      BYTEA       NOT NULL,
    last_digits VARCHAR(4)  NOT NULL,
    version     BIGINT      NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL
);

CREATE TRIGGER partner_payout_account_history AFTER UPDATE OR DELETE ON partner_payout_account
    FOR EACH ROW EXECUTE FUNCTION keep_history('partner_id', 'sealed', 'last_digits');

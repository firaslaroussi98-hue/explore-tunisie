-- What a euro costs, entered by finance (ADR-0031). Only for "about 30 euros" beside a price: everything is paid in dinars.
CREATE TABLE euro_rate (
    sequence          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    millimes_per_euro INTEGER     NOT NULL CHECK (millimes_per_euro BETWEEN 1000 AND 9999),
    entered_by        UUID        NOT NULL,
    entered_at        TIMESTAMPTZ NOT NULL
);

CREATE FUNCTION refuse_euro_rate_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'euro_rate is append-only';
END;
$$;

CREATE TRIGGER euro_rate_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON euro_rate
    FOR EACH STATEMENT EXECUTE FUNCTION refuse_euro_rate_change();

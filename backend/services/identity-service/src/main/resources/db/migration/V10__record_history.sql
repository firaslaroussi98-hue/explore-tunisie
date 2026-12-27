-- Every earlier version of a business record (ADR-0026). The database writes it, so no code can forget it.
CREATE TABLE record_history (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    table_name VARCHAR(64)  NOT NULL,
    row_id     VARCHAR(64)  NOT NULL,
    operation  VARCHAR(8)   NOT NULL,
    -- Empty for a record from before this table that does not say when it was made.
    valid_from TIMESTAMPTZ,
    valid_to   TIMESTAMPTZ  NOT NULL,
    -- Empty for the system.
    changed_by UUID,
    changed    TEXT[]       NOT NULL,
    data       JSONB        NOT NULL
);

CREATE INDEX idx_record_history_row ON record_history (table_name, row_id, id);
CREATE INDEX idx_record_history_person ON record_history (changed_by, id);

CREATE FUNCTION refuse_record_history_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'record_history is append-only';
END;
$$;

CREATE TRIGGER record_history_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON record_history
    FOR EACH STATEMENT EXECUTE FUNCTION refuse_record_history_change();

-- The first argument is the key; the others are personal details. The history names them when they change, but never
-- keeps what they were: nobody could erase it later.
CREATE FUNCTION keep_history() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    -- Counters, and what is worked out from the other columns.
    noise    CONSTANT TEXT[] := '{version,updated_at,search_text,search_titles,search_words,search_stems}';
    previous JSONB := to_jsonb(OLD) - noise;
    present  JSONB;
    key      TEXT  := previous ->> TG_ARGV[0];
    changes  TEXT[];
BEGIN
    IF TG_OP = 'UPDATE' THEN
        present := to_jsonb(NEW) - noise;
    END IF;
    SELECT array_agg(field.key ORDER BY field.key) INTO changes
      FROM jsonb_each(previous) field
     WHERE present IS NULL OR field.value IS DISTINCT FROM present -> field.key;
    IF changes IS NULL THEN
        RETURN NULL;
    END IF;
    INSERT INTO record_history (table_name, row_id, operation, valid_from, valid_to, changed_by, changed, data)
    VALUES (TG_TABLE_NAME, key, TG_OP,
            coalesce((SELECT h.valid_to FROM record_history h
                       WHERE h.table_name = TG_TABLE_NAME AND h.row_id = key ORDER BY h.id DESC LIMIT 1),
                     (previous ->> 'created_at')::timestamptz),
            clock_timestamp(), nullif(current_setting('etx.actor', true), '')::uuid, changes,
            previous - TG_ARGV[1:]);
    RETURN NULL;
END;
$$;

-- By the number of the account, as in the archive and the audit log.
CREATE TRIGGER user_profile_history AFTER UPDATE OR DELETE ON user_profile
    FOR EACH ROW EXECUTE FUNCTION keep_history('keycloak_user_id', 'email', 'first_name', 'last_name');

CREATE TRIGGER provider_profile_history AFTER UPDATE OR DELETE ON provider_profile
    FOR EACH ROW EXECUTE FUNCTION keep_history('id', 'business_name', 'contact_email', 'phone', 'address', 'registration_number', 'description');

CREATE TRIGGER provider_application_history AFTER UPDATE OR DELETE ON provider_application
    FOR EACH ROW EXECUTE FUNCTION keep_history('id', 'decision_reason');

CREATE TRIGGER provider_document_history AFTER UPDATE OR DELETE ON provider_document
    FOR EACH ROW EXECUTE FUNCTION keep_history('id');

CREATE TRIGGER account_block_history AFTER UPDATE OR DELETE ON account_block
    FOR EACH ROW EXECUTE FUNCTION keep_history('user_id');

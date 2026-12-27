-- Categories and destinations end on a date instead of being hidden (ADR-0026).
ALTER TABLE category
    ADD COLUMN valid_from DATE NOT NULL DEFAULT (now() AT TIME ZONE 'Africa/Tunis')::date,
    -- The first day on which it no longer counts.
    ADD COLUMN valid_to   DATE,
    ADD CONSTRAINT category_ends_after_start CHECK (valid_to >= valid_from);
UPDATE category SET valid_to = valid_from WHERE NOT active;
ALTER TABLE category DROP COLUMN active, ALTER COLUMN valid_from DROP DEFAULT;

ALTER TABLE destination
    ADD COLUMN valid_from DATE NOT NULL DEFAULT (now() AT TIME ZONE 'Africa/Tunis')::date,
    ADD COLUMN valid_to   DATE,
    ADD CONSTRAINT destination_ends_after_start CHECK (valid_to >= valid_from);
UPDATE destination SET valid_to = valid_from WHERE NOT active;
ALTER TABLE destination DROP COLUMN active, ALTER COLUMN valid_from DROP DEFAULT;

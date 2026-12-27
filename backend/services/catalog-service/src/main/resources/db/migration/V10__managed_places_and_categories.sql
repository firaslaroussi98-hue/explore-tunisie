-- Administrators change these on a page. The version refuses a change from an old page.
ALTER TABLE category ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE destination
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0;

CREATE EXTENSION IF NOT EXISTS unaccent SCHEMA public;
CREATE EXTENSION IF NOT EXISTS pg_trgm SCHEMA public;

-- One spelling for everyone: no capitals, no accents, and one form for the Arabic letters that people
-- write in several ways (alef with or without hamza, final ya, ta marbuta), without vowel signs and
-- without the article, which is joined to its word.
CREATE FUNCTION search_normal(words text) RETURNS text
    LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
    RETURN regexp_replace(
        translate(regexp_replace(public.unaccent('public.unaccent'::regdictionary, lower(words)),
                                 '[\u0640\u064B-\u065F\u0670]', '', 'g'),
                  U&'\0623\0625\0622\0671\0649\0629', U&'\0627\0627\0627\0627\064A\0647'),
        '(^|\s)[\u0648\u0628\u0643\u0641]?\u0627\u0644(?=\S{3})', '\1', 'g');

-- A text may be in any of the three languages, so it is reduced to word stems in each of them.
-- The Arabic stemmer knows its own spellings and needs the original letters.
CREATE FUNCTION search_stems(words text) RETURNS tsvector
    LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
    RETURN to_tsvector('pg_catalog.simple', search_normal(words))
        || to_tsvector('pg_catalog.french', search_normal(words))
        || to_tsvector('pg_catalog.english', search_normal(words))
        || to_tsvector('pg_catalog.arabic', words);

-- One word that a visitor typed. From three letters on, the start of a word is enough.
CREATE FUNCTION search_word(word text) RETURNS tsquery
    LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
    RETURN to_tsquery('pg_catalog.simple', quote_literal(search_normal(word))
                          || CASE WHEN length(word) >= 3 THEN ':*' ELSE '' END)
        || plainto_tsquery('pg_catalog.french', search_normal(word))
        || plainto_tsquery('pg_catalog.english', search_normal(word))
        || plainto_tsquery('pg_catalog.arabic', word);

-- "the", "à", "في": words that say nothing about an activity.
CREATE FUNCTION search_ignores(word text) RETURNS boolean
    LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
    RETURN numnode(plainto_tsquery('pg_catalog.french', lower(word))) = 0
        OR numnode(plainto_tsquery('pg_catalog.english', lower(word))) = 0
        OR numnode(plainto_tsquery('pg_catalog.arabic', lower(word))) = 0;

ALTER TABLE activity ADD COLUMN search_titles TEXT NOT NULL DEFAULT '';

UPDATE activity a
   SET search_titles = coalesce((SELECT string_agg(t.value ->> 'title', E'\n')
                                   FROM activity_revision r, jsonb_each(r.content -> 'texts') t
                                  WHERE r.id = a.live_revision_id), ''),
       -- People also search for "hiking" or for the place.
       search_text = concat_ws(E'\n', a.search_text, c.name_fr, c.name_ar, c.name_en, d.name_fr, d.name_ar, d.name_en)
  FROM category c, destination d
 WHERE a.live_revision_id IS NOT NULL AND c.id = a.category_id AND d.id = a.destination_id;

ALTER TABLE activity
    ADD COLUMN search_words TEXT GENERATED ALWAYS AS (search_normal(search_text)) STORED,
    -- A word in a title counts more than one in a description.
    ADD COLUMN search_stems TSVECTOR GENERATED ALWAYS AS
        (setweight(search_stems(search_titles), 'A') || search_stems(search_text)) STORED;

CREATE INDEX idx_activity_search_stems ON activity USING gin (search_stems);
CREATE INDEX idx_activity_search_words ON activity USING gin (search_words public.gin_trgm_ops);

-- Copy of the free places that booking-service announces, for the date filter. booking-service stays the
-- owner and has the last word when someone books.
CREATE TABLE session_copy (
    session_id  UUID PRIMARY KEY,
    activity_id UUID        NOT NULL,
    start_at    TIMESTAMPTZ NOT NULL,
    status      VARCHAR(16) NOT NULL,
    remaining   INTEGER     NOT NULL,
    version     BIGINT      NOT NULL
);

CREATE INDEX idx_session_copy_activity ON session_copy (activity_id, start_at);

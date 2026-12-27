# ADR-0019: PostgreSQL does the search, and catalog-service keeps a copy of the free places

**Status:** Accepted, 2026-12-26

## Context

Visitors write in three languages, with or without accents, and with mistakes. They also want to filter by
date, but only booking-service knows the sessions and their free places.

## Decision

- Full-text search in PostgreSQL. The titles, texts, category and place of an approved version are
  reduced to word stems in French, English and Arabic at the same time. Accents, Arabic spelling variants
  and the Arabic article do not matter. Every word must be found, except words like
  "the" next to others; words in a title count more.
- Only when nothing matches, words that are spelled alike are accepted (`pg_trgm`, similarity 0.36).
  `ActivitySearchIT` holds the examples that fix this number in place.
- booking-service publishes the whole state of a session on `booking.availability.v1` after every change of
  its free places, with a version that grows. catalog-service copies it and ignores older versions.
- The date filter reads this copy. A day is a day in Tunisia, and a session that has started is not free.

## Consequences

- No separate search server to run. Two swapped letters in a short word are not always found.
- The copy is a few seconds late. A visitor may see an activity whose last place was just taken;
  booking-service decides again when they book.
- Category and place names are copied into the search text at approval. Since [ADR-0025](0025-pages-for-administrators.md) renaming one updates it.
- Every booking writes one more event.

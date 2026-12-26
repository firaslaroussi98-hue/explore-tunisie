# ADR-0016: A published activity changes only when staff approve a new version

**Status:** Accepted, 2026-12-26

## Context

An edit used to change the published activity at once, without a check. The brief wants edits to wait for
approval while the public version stays online, and texts in French, Arabic and English.

## Decision

- What a provider writes is a version (`activity_revision`), stored as one JSON document. At most one
  version per activity is open: a draft, waiting, or rejected.
- Approval copies the version to the `activity` row, which public pages, search and events read. A
  rejection changes nothing there. The price is part of the version, so it also needs approval.
- Every write names the version number it read. Staff therefore approve exactly what they saw.
- A version may be incomplete until it is sent. One complete language is enough. A translation must have
  every text that the original has. A visitor without a translation sees the original, with a label.
- Approving a version of a suspended activity makes it public again; the staff page says so.
- Nobody decides about an activity of their own.
- All events of an activity are on one ordered topic, `catalog.activity.v1`, with the whole public state.

## Consequences

- Fields inside the JSON have no database constraints; the domain class checks them.
- Old approved versions stay, so what was public at a given time can be found.
- A small correction also waits for staff. If this becomes too much work, some fields can be exempted later.

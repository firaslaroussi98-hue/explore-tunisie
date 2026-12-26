# ADR-0017: Visitors get resized copies of photos, never the original

**Status:** Accepted, 2026-12-26

## Context

Photos from a phone are large and contain the place and sometimes the name of the photographer. A file
sent by a provider may also be something else than a photo.

## Decision

- Upload works as for documents ([ADR-0014](0014-private-documents.md)); that code moved to
  `etx-commons`. Photos have their own private bucket and their own keys.
- [imgproxy](https://imgproxy.net) makes WebP copies in three widths. It can only read the photo bucket.
  Addresses are signed, so nobody can ask for other sizes or files. Visitors reach it through the
  gateway at `/images/`.
- "Complete" accepts a photo only when imgproxy could really read it.
- The copies contain no place, camera or name. imgproxy keeps the name by default; `kcr:0` in each
  address stops this. A test checks it.
- JPEG, PNG or WebP, 15 MB, 10 photos per version, 40 stored per activity. A photo that no version uses is
  removed after 24 hours. No video.

## Consequences

- Copies are made on request. Production needs a cache in front of `/images/`.
- A signed address keeps working after an activity is suspended, for somebody who already has it.
- The original keeps its metadata in the private storage.
- The table `activity_media` was removed. Nothing could ever upload a file for it.

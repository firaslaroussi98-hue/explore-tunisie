# ADR-0014: Private documents go straight to an S3 storage

**Status:** Accepted, 2026-12-25

## Context

People who apply as a provider send an identity document and business papers. These are personal data.
The brief refuses MinIO.

## Decision

- SeaweedFS in development. The code uses only the S3 interface, so production may use a hosted storage.
- The browser uploads with a link valid for five minutes. The exact size and type are part of its
  signature. File names are random; nothing about the person appears in the storage.
- "Complete" copies the file to a place the applicant cannot write to, then checks the size and the first
  bytes of the copy. A file that is not a PDF, JPEG or PNG is removed.
- Staff get a download link valid for one minute, always as an attachment. Each opening is in the audit log.
- A link still works for a few minutes after its document was accepted or removed. The files of a removed
  document go at once, and an hour after the announcement both places are emptied again.
- Uploads unfinished after an hour are removed. Documents of a rejected application are removed after 90
  days. Those of an approved provider stay while the account is active.

## Consequences

- Files never pass through our services.
- The first bytes show the type, not that a file is harmless. There is no virus scan.
- The storage must be reachable by browsers and must accept requests from the address of the site only.
- The INPDP must confirm the 90 days. Drafts that are never submitted have no limit yet.

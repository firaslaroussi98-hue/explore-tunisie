# Frontend

One npm workspace. Run everything from this folder; commands are in [CLAUDE.md](../CLAUDE.md).

| Folder | What | Served at |
| --- | --- | --- |
| `traveler-web` | Public site, rendered on the server, in French, Arabic and English | `/` |
| `backoffice` | Providers and staff, in the same three languages | `/backoffice/` |
| `shared` | API client, types generated from OpenAPI, session, texts and parts used by both sites | |
| `shared/places` | Photos, chart and credits of each destination ([ADR-0018](../docs/adr/0018-look-of-the-public-site.md)) | |
| `api` | OpenAPI documents the types are generated from | |
| `e2e` | Browser tests against a running system | |

Always open the sites through the gateway, http://localhost:8080. Opened on their own port they have
no login and no API.

## What the back office can do

- Anyone signed in: apply as a provider, with private documents.
- Provider: see their activities and bookings, edit the public profile. The activity editor and
  schedules come with milestones 3 and 5.
- Moderator and administrator: review provider applications, suspend a provider, moderate reviews.

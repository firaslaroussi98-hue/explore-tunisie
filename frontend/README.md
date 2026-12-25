# Frontend

One npm workspace. Run everything from this folder; commands are in [CLAUDE.md](../CLAUDE.md).

| Folder | What | Served at |
| --- | --- | --- |
| `traveler-web` | Public site, rendered on the server, in French, Arabic and English | `/` |
| `provider-portal` | Provider's own activities and bookings | `/provider/` |
| `admin-portal` | Staff. Only review moderation works | `/admin/` |
| `shared` | API client, types generated from OpenAPI, session, portal access check | |
| `api` | OpenAPI documents the types are generated from | |
| `e2e` | Browser tests against a running system | |

Always open the sites through the gateway, http://localhost:8080. Opened on their own port they have
no login and no API.

## What the portals cannot do yet

Both portals were drawn before their services. A screen without a service says "Not built yet".

- Provider portal, working: list of activities, list of bookings. Not built: dashboard, profile,
  activity editor, schedules, reviews, analytics.
- Admin portal, working: pending reviews, approve and reject. Not built: everything else.

Their texts are still partly English only. Both applications become one `backoffice` in milestone 2.

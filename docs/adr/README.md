# Architecture Decision Records

Short, immutable records of decisions that are expensive to reverse. Each states the context,
the decision, and its consequences.

| ADR | Title | Status |
| --- | --- | --- |
| [0001](0001-microservices-architecture.md) | Microservices architecture and repository layout | Accepted |
| [0002](0002-dependency-versions.md) | Pinned platform versions (Java 17 baseline) | Replaced by 0012 |
| [0003](0003-persistence-and-migrations.md) | Pragmatic persistence model and migrations | Accepted, money rule replaced by 0013 |
| [0004](0004-transactional-outbox.md) | Transactional outbox for domain events | Accepted |
| [0005](0005-security-and-dev-fallback.md) | OIDC resource servers with an explicit dev fallback | Dev fallback replaced by 0011 |
| [0006](0006-capacity-control.md) | Oversell-proof capacity control | Accepted |
| [0007](0007-hexagonal-backend-frontend-split.md) | Hexagonal services and backend/frontend split | Accepted |
| [0008](0008-payment-provider-sandbox.md) | Payment provider port and dev-only sandbox | Replaced by 0021 |
| [0009](0009-react-frontend.md) | React frontend with a server-rendered public site | Accepted |
| [0010](0010-gateway-sessions.md) | The gateway holds the login session | Accepted |
| [0011](0011-no-security-switch.md) | No switch that turns security off | Accepted |
| [0012](0012-versions-december-2026.md) | Platform versions, December 2026 | Accepted |
| [0013](0013-money-in-millimes.md) | Money as integer minor units | Accepted |
| [0014](0014-private-documents.md) | Private documents go straight to an S3 storage | Accepted |
| [0015](0015-provider-access-in-keycloak.md) | identity-service gives the provider role in Keycloak | Accepted |
| [0016](0016-activity-versions.md) | A published activity changes only when staff approve a new version | Accepted |
| [0017](0017-activity-photos.md) | Visitors get resized copies of photos, never the original | Accepted |
| [0018](0018-look-of-the-public-site.md) | The public site shows large photos, and its map is our own sea chart | Accepted |
| [0019](0019-search-and-free-dates.md) | PostgreSQL does the search, with a copy of the free places | Accepted |
| [0020](0020-booking-rules.md) | booking-service knows the activities itself, and who is named in a booking | Accepted |
| [0021](0021-payment-attempts.md) | A payment has several attempts; only the payment company says whether one succeeded | Accepted |
| [0022](0022-cancellation-and-earnings.md) | A cancellation gives back what was agreed, once, and the rest is shared with the provider | Accepted |
| [0023](0023-notifications.md) | An email waits until it can be sent, and the address of a person stays in Keycloak | Accepted |
| [0024](0024-reviews.md) | Only somebody who came can review, once, without a name, and staff read it first | Accepted |
| [0025](0025-pages-for-administrators.md) | Failed events wait in the service that could not handle them, and administrators run the site without the database | Accepted |
| [0026](0026-end-dates-instead-of-deletion.md) | Things end on a date instead of being deleted, can be restored for a year, and every change is kept | Accepted |
| [0027](0027-security-and-reliability.md) | Several layers of protection, and the team hears of a problem first | Accepted |
| [0028](0028-remaining-limits.md) | Nothing that a visitor, a provider or the team needs is left to a developer | Accepted |
| [0029](0029-all-of-tunisia.md) | Regions, our own map of Tunisia, and a search near the visitor that stores no position | Accepted |
| [0030](0030-trips-with-nights-and-pickup.md) | Trips with nights need a checked licence; the last moment to book; pickup, whose address only the booked provider sees | Accepted |
| [0031](0031-prices-in-euros-and-partners.md) | About how many euros a price is, while everything is paid in dinars; hotels that bring travelers get a share | Accepted |
| [0032](0032-the-assistant.md) | The assistant only chooses between our answers and our filters; its own service, its own free model, nothing kept | Accepted |

## Adding an ADR

Create `NNNN-short-title.md` with sections **Status**, **Context**, **Decision**,
**Consequences**. Never edit an accepted ADR's decision; supersede it with a new one.

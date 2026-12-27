# System architecture

## Style

Microservices (target architecture Option B). Each service has a single responsibility, its
own deployable artifact, its own database, explicit REST/event contracts, independent
configuration, health checks and observability. A monorepo keeps development convenient
while every service remains independently buildable and deployable.

```
                    ┌──────────────────────────┐
  browser ─────────▶│     API Gateway          │  (Spring Cloud Gateway)
 (site, back office,│  login session, CSRF,    │
  same origin)      │  rate limits, routing    │
                    └───────────┬──────────────┘
                                │  REST (JWT)
     ┌──────────────┬───────────┼───────────┬───────────────┬──────────────┐
     ▼              ▼           ▼           ▼               ▼              ▼
 identity       catalog      booking     payment         review      notification
 -service       -service     -service    -service        -service    -service
 identity_db    catalog_db   booking_db  payment_db      review_db   notification_db
     │              │            │           │               │             │
     └──────────────┴────────────┴───── Kafka ──────────────┴─────────────┘
                                (domain events, outbox)
     Keycloak (identity)   Valkey (sessions)   OpenTelemetry (optional)
```

All seven services exist. What each one still misses is in [roadmap.md](roadmap.md). The gateway also
serves the public site and the back office, so login and the API share one origin.

## Internal layering (hexagonal)

The repository is split into `backend/` and `frontend/`; no backend module depends on the
frontend. Every backend service is a hexagon:

```
adapter/in/web|messaging|scheduler   -> application -> domain
adapter/out/persistence|gateway      -> implements application/port/out
```

- `domain/` contains entities, value objects and invariants; it must not depend on
  application, adapters or shared infrastructure.
- `application/` contains use cases and outbound **ports** (`application/port/out`).
- `adapter/in/` translates HTTP, Kafka and scheduled triggers into use-case calls.
- `adapter/out/` implements persistence, provider gateways and messaging adapters.
- `shared/` contains framework wiring (security, error mapping, outbox publisher).

ArchUnit tests in each service enforce domain isolation, and payment additionally enforces
that its application layer never depends on adapters. JPA annotations on domain entities
are accepted as persistence metadata (pragmatic hexagonal), but no Spring bean or adapter
may leak into the domain. See [ADR-0007](adr/0007-hexagonal-backend-frontend-split.md).

## Communication rules

- **REST** for synchronous request/response that a caller needs immediately.
- **Kafka** for asynchronous propagation of facts and for workflows spanning services.
- Kafka is never used as a database nor for every synchronous read.
- Every service enforces its own authorization; the gateway is not a security boundary.
- No service calls another one over HTTP: each keeps a copy of what it needs from events. A future call needs an explicit timeout, and must
  avoid indiscriminate retries on non-idempotent operations.

## Data ownership

Each service is the only writer of its database and never reads another service's tables.
Database servers may be shared in development but credentials are isolated per service.
See [03-service-map.md](03-service-map.md).

## Reliability patterns

| Concern | Pattern |
| --- | --- |
| Losing events on crash between commit and publish | Transactional Outbox (written in the same transaction) |
| Duplicate delivery | Idempotent consumers and idempotent state transitions |
| Oversell under concurrency | Atomic conditional SQL update + DB row locks (ADR-0006) |
| Duplicate booking requests | Required `Idempotency-Key` header + unique constraint |
| Expired payment holds | Booking expiry job releases capacity, one booking per transaction, session locked first; payment job ends the payment and keeps asking about open attempts; both are idempotent |
| Poison messages | Bounded retries, then the table `failed_event` of the service, with a page to handle them again (ADR-0025) |
| Tracing across services | Correlation ID (MDC) propagated via `X-Correlation-Id` |
| Slow dependency | Explicit connect/read timeouts, no DB transaction held during external call |

## Event envelope

All events use a common envelope (`tn.exploretunisia.commons.event.EventEnvelope`):
`eventId`, `eventType`, `schemaVersion`, `occurredAt`, `aggregateId`, `correlationId`,
`payload`. The event type name is also the Kafka topic name. Payloads avoid unnecessary
personal data. See [events/README.md](events/README.md).

## Security model

Keycloak issues OIDC tokens, which stay in the gateway's session. Services act as OAuth 2.0 resource servers and enforce
role-based access plus object-level ownership. See [security.md](security.md).

## Files

Browsers upload straight to a private S3 storage with a short signed link; services keep only the key, type
and size. Documents are opened by staff only ([ADR-0014](adr/0014-private-documents.md)). Visitors see
resized copies of photos, made by imgproxy ([ADR-0017](adr/0017-activity-photos.md)).

## Observability

Every service has a health check, correlation IDs in its logs, and OpenTelemetry export, off by default
(`OTLP_EXPORT_ENABLED`).

## Deployment

Containers per service, environment-driven configuration, TLS and secret management at the
edge, database backups, and rollback strategy — see [deployment.md](deployment.md).
Kubernetes is deliberately **not** introduced yet; Compose is sufficient for current needs.

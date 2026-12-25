# System architecture

## Style

Microservices (target architecture Option B). Each service has a single responsibility, its
own deployable artifact, its own database, explicit REST/event contracts, independent
configuration, health checks and observability. A monorepo keeps development convenient
while every service remains independently buildable and deployable.

```
                    ┌──────────────────────────┐
  React apps ──────▶│     API Gateway          │  (Spring Cloud Gateway)
 (traveler/provider │  routing, rate limiting, │
      /admin)       │  correlation-id, edge    │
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
     MinIO (media)   Keycloak (identity)   Prometheus/Grafana/OTel (observability)
```

**Implemented now:** api-gateway, catalog-service, booking-service, identity-service,
payment-service, `backend/libs/etx-commons`, Docker Compose infrastructure, traveler-web
frontend. **Planned:** review, notification, provider/admin portals (see
[roadmap.md](roadmap.md)).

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
- Cross-service synchronous calls use explicit timeouts (see booking → catalog client) and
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
| Duplicate booking requests | `Idempotency-Key` header + unique constraint |
| Expired payment holds | Booking expiry job releases capacity; payment expiry job expires the payment; both are idempotent |
| Poison messages | Bounded retries + `<topic>.DLT` dead-letter topics |
| Tracing across services | Correlation ID (MDC) propagated via `X-Correlation-Id` |
| Slow dependency | Explicit connect/read timeouts, no DB transaction held during external call |

## Event envelope

All events use a common envelope (`tn.exploretunisia.commons.event.EventEnvelope`):
`eventId`, `eventType`, `schemaVersion`, `occurredAt`, `aggregateId`, `correlationId`,
`payload`. The event type name is also the Kafka topic name. Payloads avoid unnecessary
personal data. See [events/README.md](events/README.md).

## Security model

Keycloak issues OIDC tokens. Services act as OAuth 2.0 resource servers and enforce
role-based access plus object-level ownership. Roles: `TRAVELER`, `PROVIDER`, `ADMIN`,
`SERVICE`. See [security.md](security.md).

## Media

MinIO stores binaries; services store only metadata (object key, type, size, visibility).
Public activity media lives in a public bucket; provider verification documents stay in a
private bucket. Presigned upload flow is planned (see roadmap).

## Observability

Spring Boot Actuator, Micrometer, Prometheus endpoint, and OpenTelemetry tracing bridge are
on the classpath in all services; correlation IDs are attached to logs. Dashboards and OTel
collector deployment are planned.

## Deployment

Containers per service, environment-driven configuration, TLS and secret management at the
edge, database backups, and rollback strategy — see [deployment.md](deployment.md).
Kubernetes is deliberately **not** introduced yet; Compose is sufficient for current needs.

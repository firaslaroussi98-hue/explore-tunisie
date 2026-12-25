# ADR-0007: Hexagonal services and a hard backend/frontend split

- **Status:** Accepted
- **Date:** 2026-10-20

## Context

The first increment used a single root Maven build that also contained the frontend path.
That blurred the boundary between deployables and made the repository look monolithic.
Inside services, web, persistence and messaging concerns were mixed with use cases in a
few places, which made business rules harder to test and allowed adapters to leak inward.

## Decision

- Split the repository into `backend/` and `frontend/traveler-web/`. The Maven aggregator
  lives at `backend/pom.xml`; frontend tooling is independent and never part of the backend
  build.
- Keep **microservices** as the system architecture: one deployable per bounded context,
  one database per service, Kafka for facts, REST only for synchronous reads/commands.
- Use **hexagonal architecture inside each service**:
  - `domain/` — entities, value objects, invariants. No Spring beans, no adapters, no
    application or shared dependencies.
  - `application/` — use cases and outbound **ports** (`application/port/out`).
  - `adapter/in/` — HTTP, Kafka listeners and schedulers.
  - `adapter/out/` — JPA repositories, provider gateways and other integrations.
  - `shared/` — framework wiring shared by adapters (security, error mapping, outbox).
- Enforce the dependency direction with ArchUnit on every build. Payment-service also
  enforces that `application` never depends on `adapter`.

## Consequences

- Backend and frontend can be built, versioned and deployed independently.
- Use cases are testable without HTTP or a database; provider calls are behind a port.
- Domain entities still carry JPA annotations (pragmatic hexagonal) to avoid a separate
  persistence model. ArchUnit therefore bans Spring and cross-layer dependencies in
  `domain`, but tolerates JPA/Hibernate metadata.
- Existing services keep their repository interfaces under `adapter/out/persistence`; new
  code (payment) uses `application/port/out`. Migrating the remaining repositories is an
  incremental refactor, not a behaviour change.

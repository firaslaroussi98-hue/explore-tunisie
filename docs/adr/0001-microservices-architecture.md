# ADR-0001: Microservices architecture and repository layout

- **Status:** Accepted
- **Date:** 2026-10-19

## Context

The platform spans identity, catalog, booking, payments, reviews and notifications with
distinct scaling, failure and security characteristics. A single monolith would be simpler
to start but would couple these concerns and make the payment/booking boundaries harder to
enforce and reason about. We also want independent deployability.

## Decision

- Build a **microservices** architecture; each service owns its data and exposes REST +
  Kafka contracts.
- Use a **monorepo** split into `backend/` and `frontend/`, with Maven multi-modules
  (`backend/services/*`) plus a small shared library (`backend/libs/etx-commons`).
- The backend never imports frontend code; the frontend consumes the API gateway.
- Keep shared code to **domain-free primitives only** (error envelope, correlation filter,
  page/event wrappers). No business logic in shared code.
- Communication: REST for synchronous needs, Kafka for facts/workflows. Kafka is not a
  database and not used for arbitrary synchronous reads.

## Consequences

- Clear ownership and independent deployment/scaling per service.
- Requires discipline: no cross-service DB access, explicit contracts, eventual consistency.
- Monorepo keeps tooling and refactors cheap while services stay individually buildable.
- Distributed tracing, contract testing and operational tooling become important (planned).

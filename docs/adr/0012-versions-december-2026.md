# ADR-0012: Platform versions, December 2026 (replaces ADR-0002)

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

The project was on Java 17, Spring Boot 3.3 and React 18.

## Decision

- Java 25, Spring Boot 4.2, Spring Cloud 2026.0 (gateway only), PostgreSQL 18, Keycloak 26.8.4 or later.
- Kafka **4.4.0** instead of the brief's 4.3.x: it is the version Spring Boot 4.2 manages for the client.
- TypeScript 5.9 rather than 6.0, because the API type generator does not accept 6.0 yet.
- MinIO is removed (archived upstream). SeaweedFS arrives with uploads, in milestone 2.

## Consequences

- Exact versions live in `backend/pom.xml`, `frontend/package-lock.json` and the Compose file.

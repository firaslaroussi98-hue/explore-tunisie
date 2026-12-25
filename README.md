# Explore Tunisia

A tourism experience marketplace connecting travelers with verified local activity
providers. Built as a set of independently deployable microservices with an event-driven
backbone.

> **Name is temporary.** The platform starts focused on El Haouaria, Tunisia, and is
> modelled to expand to other destinations without schema changes.

The backend and frontend are fully separated. Each service is an independently
deployable microservice built internally with hexagonal (ports and adapters) layering.
See [`docs/roadmap.md`](docs/roadmap.md) for what is implemented vs. planned.

## Repository layout

```
explore-tunisia/
  backend/
    pom.xml                    Maven aggregator (backend only)
    libs/etx-commons/          Small, stable cross-service primitives (no domain logic)
    services/
      catalog-service/         Activities, categories, destinations      (catalog_db)
      booking-service/         Schedules, capacity, bookings             (booking_db)
      identity-service/        Users, provider profiles, verification    (identity_db)
      payment-service/         Payments, verified webhooks, refunds      (payment_db)
      review-service/          Reviews, ratings, eligibility, moderation (review_db)
      notification-service/    Email & in-app delivery tracking, retries (notification_db)
      api-gateway/             Routing, edge auth, rate limiting (Spring Cloud Gateway)
  frontend/
    traveler-web/              React + TypeScript + Vite traveler app
    provider-portal/           React + TypeScript provider management portal
    admin-portal/              React + TypeScript admin and moderation portal
  infra/
    docker-compose/            Local PostgreSQL, Kafka, MinIO, Keycloak, Redis
    keycloak/                  Realm export (roles, clients, dev users)
  docs/                        Product, architecture, ADRs, API + event contracts
  .github/workflows/           CI pipeline
```

## Architecture in one paragraph

Microservices own their data and communicate through Kafka events (transactional outbox,
idempotent consumers); synchronous calls are limited to read-time lookups. Inside every
service, `domain/` is isolated, `application/` holds use cases and outbound ports, and
`adapter/in` / `adapter/out` hold HTTP, Kafka, persistence and provider integrations.
`backend/` never imports `frontend/`, and the gateway is the only public entry point.

## Technology

| Area            | Choice                                                        |
| --------------- | ------------------------------------------------------------- |
| Backend         | Java 17, Spring Boot 3.3.5, Spring Cloud 2023.0.5             |
| Data            | PostgreSQL 16, Flyway migrations                              |
| Messaging       | Apache Kafka (transactional outbox + idempotent consumers)    |
| Identity        | Keycloak (OAuth 2.0 / OIDC), Spring Security resource server  |
| Media           | MinIO (S3-compatible)                                         |
| Frontend        | React 18, TypeScript (strict), Vite, TanStack Query, i18next  |
| Testing         | JUnit 5, Mockito, Testcontainers, Vitest, React Testing Library |
| Build           | Maven (multi-module), npm                                     |

## Prerequisites

- JDK 17+ (JDK 21 also supported; the build auto-targets it via the `jdk21` profile)
- Maven 3.9+
- Node.js 20+ and npm
- Docker + Docker Compose (for local infrastructure and integration tests)

## Quick start

### 1. Start local infrastructure

```bash
cd infra/docker-compose
cp .env.example .env        # adjust if needed
docker compose up -d postgres kafka minio minio-init keycloak redis
```

### 2. Run the backend services

```bash
cd backend
# Run each in its own terminal, or use the compose `apps` profile.
mvn -pl services/catalog-service -am spring-boot:run
mvn -pl services/booking-service -am spring-boot:run
mvn -pl services/identity-service -am spring-boot:run
mvn -pl services/payment-service -am spring-boot:run
mvn -pl services/review-service -am spring-boot:run
mvn -pl services/notification-service -am spring-boot:run
mvn -pl services/api-gateway -am spring-boot:run
```

Or run each service from your IDE. Services default to:
- api-gateway → http://localhost:8080
- catalog-service → http://localhost:8082 (Swagger UI at `/swagger-ui.html`)
- booking-service → http://localhost:8083 (Swagger UI at `/swagger-ui.html`)
- identity-service → http://localhost:8084 (Swagger UI at `/swagger-ui.html`)
- payment-service → http://localhost:8085 (Swagger UI at `/swagger-ui.html`)
- review-service → http://localhost:8086 (Swagger UI at `/swagger-ui.html`)
- notification-service → http://localhost:8087 (Swagger UI at `/swagger-ui.html`)

For a quick local run without Keycloak, start with `SECURITY_ENABLED=false`.

### 3. Run the frontend apps

```bash
# Traveler Web (Port 5173)
cd frontend/traveler-web && npm install && npm run dev

# Provider Portal (Port 3001)
cd frontend/provider-portal && npm install && npm run dev

# Admin Portal (Port 3002)
cd frontend/admin-portal && npm install && npm run dev
```

## Testing

```bash
cd backend
mvn test                    # fast unit, web-slice and ArchUnit tests (no Docker needed)
mvn verify                  # + Testcontainers integration tests (needs Docker)

cd frontend/traveler-web
npm run typecheck && npm test && npm run build

cd frontend/provider-portal
npm run type-check && npm test && npm run build

cd frontend/admin-portal
npm run type-check && npm test && npm run build
```

## Documentation

Start with [`docs/README.md`](docs/README.md) for the documentation index.

## Status and honesty notes

- Backend `mvn test` was **executed and passes**: 37 tests across domain, web-slice and
  ArchUnit suites.
- The frontend typecheck, component test, and production build were **executed and pass**.
- The payment provider is a **development-only sandbox**. Production must use a verified
  real adapter or `PAYMENT_PROVIDER=none`; no real provider was invented or tested here.
- Testcontainers integration tests (e.g. booking concurrency) are authored but were **not
  executed in this environment** because Docker was unavailable; they run in CI.
- The Docker Compose stack and container images are authored but **have not been run**
  in this environment.

# Local development

## Prerequisites

- JDK 17+ — set `JAVA_HOME` to it. On Windows:
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
  ```
- Maven 3.9+
- Node.js 20+ and npm
- Docker + Docker Compose (for infrastructure and integration tests)

## 1. Infrastructure

```bash
cd infra/docker-compose
cp .env.example .env
docker compose up -d postgres kafka minio minio-init keycloak redis
```

Brought up by the compose file:

| Component | Port(s) | Notes |
| --- | --- | --- |
| PostgreSQL 16 | 5432 | Creates `catalog_db`, `booking_db`, ... via `init/postgres/01-databases.sql`; enables `pg_trgm` |
| Kafka (KRaft) | 29092 (host), 9092 (internal) | Dual listeners so services in Docker and on the host can both reach it |
| MinIO | 9000 / 9001 (console) | `init/minio/create-buckets.sh` creates public + private buckets |
| Keycloak | 8081 | Imports `infra/keycloak/realm-export.json` (realm `explore-tunisia`) on start |
| Redis | 6379 | Required by the API gateway rate limiter |

The application services themselves can also be run in Docker under the `apps` profile once
their images are built.

## 2. Backend services

```bash
cd backend

# whole reactor
mvn test

# run a single service
mvn -pl services/catalog-service -am spring-boot:run
mvn -pl services/booking-service -am spring-boot:run
mvn -pl services/identity-service -am spring-boot:run
mvn -pl services/payment-service -am spring-boot:run
mvn -pl services/api-gateway -am spring-boot:run
```

Ports: gateway `8080`, catalog `8082`, booking `8083`, identity `8084`, payment `8085`.
Swagger UI: `http://localhost:<port>/swagger-ui.html` (business services).

To run without Keycloak during development, start with `SECURITY_ENABLED=false` (mapped to
`etx.security.enabled`). This is **local only**.

## 3. Frontend

```bash
cd frontend/traveler-web
cp .env.example .env         # VITE_API_BASE_URL etc.
npm install
npm run dev                  # http://localhost:5173
```

## 4. Dev identities (Keycloak realm import)

| Username | Password | Roles |
| --- | --- | --- |
| `admin1` | `password` | ADMIN |
| `provider1` | `password` | PROVIDER (+ `provider_id` claim) |
| `traveler1` | `password` | TRAVELER |

Clients: `explore-tunisia-web` (public, PKCE) and `etx-service` (confidential,
client-credentials, for `/internal/**`).

## Typical loop

1. `docker compose up -d` the dependencies.
2. Run the service(s) you are changing.
3. `mvn test` for fast feedback; `mvn verify` before pushing (needs Docker).
4. `npm test` / `npm run dev` in the frontend.

## Notes

- Hibernate runs `ddl-auto=validate`; add a Flyway migration for any schema change.
- Correlation ids flow via `X-Correlation-Id`; grep logs by that value when debugging.
- If Docker is unavailable, you can still run `mvn test` and all frontend scripts; only
  `mvn verify` (Testcontainers) and the compose stack require Docker.

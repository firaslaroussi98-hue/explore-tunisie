# Deployment and operations

## Configuration model

Twelve-factor: all configuration comes from the environment; no secrets in the image or repo.

| Variable | Service(s) | Purpose |
| --- | --- | --- |
| `CATALOG_DB_URL` / `_USER` / `_PASSWORD` | catalog | Catalog database |
| `BOOKING_DB_URL` / `_USER` / `_PASSWORD` | booking | Booking database |
| `IDENTITY_DB_URL` / `_USER` / `_PASSWORD` | identity | Identity database |
| `PAYMENT_DB_URL` / `_USER` / `_PASSWORD` | payment | Payment database |
| `REVIEW_DB_URL` / `_USER` / `_PASSWORD` | review | Review database |
| `NOTIFICATION_DB_URL` / `_USER` / `_PASSWORD` | notification | Notification database |
| `KAFKA_BOOTSTRAP_SERVERS` | all | Kafka brokers |
| `KEYCLOAK_JWK_SET_URI` | all | Keycloak JWKS endpoint |
| `SECURITY_ENABLED` | all | Maps to `etx.security.enabled`; **must be `true`** in production |
| `CATALOG_SERVICE_URL` | gateway, booking | Base URL of catalog-service |
| `IDENTITY_SERVICE_URL` | gateway, notification | Base URL of identity-service |
| `PAYMENT_SERVICE_URL` | gateway | Base URL of payment-service |
| `BOOKING_SERVICE_URL` | gateway, review, notification | Base URL of booking-service |
| `REVIEW_SERVICE_URL` | gateway | Base URL of review-service |
| `NOTIFICATION_SERVICE_URL` | gateway | Base URL of notification-service |
| `PAYMENT_PROVIDER` | payment | `none` (default) or `sandbox` (dev only) |
| `ETX_PAYMENT_SANDBOX_WEBHOOK_SECRET` | payment | HMAC secret, **>= 16 chars**, dev only |
| `REDIS_HOST` / `REDIS_PORT` | gateway | Rate-limiter store |
| `MINIO_ENDPOINT` / `_ACCESS_KEY` / `_SECRET_KEY` | media flows (planned) | Object storage; services currently store only object keys |
| `VITE_API_BASE_URL` | frontend build | Gateway base URL baked at build time |
| `VITE_KEYCLOAK_URL` / `_REALM` / `_CLIENT_ID` | frontend build | Keycloak URL/realm/client baked at build time |

## Containers

Each service has a multi-stage `Dockerfile` (build stage compiles with Maven; runtime stage
uses a slim JRE). The Docker **build context is `backend/`** because the build needs the
parent POM and `backend/libs/etx-commons`:

```bash
cd backend
docker build -f services/catalog-service/Dockerfile -t etx/catalog-service:latest .
docker build -f services/booking-service/Dockerfile -t etx/booking-service:latest .
docker build -f services/identity-service/Dockerfile -t etx/identity-service:latest .
docker build -f services/payment-service/Dockerfile -t etx/payment-service:latest .
docker build -f services/review-service/Dockerfile -t etx/review-service:latest .
docker build -f services/notification-service/Dockerfile -t etx/notification-service:latest .
docker build -f services/api-gateway/Dockerfile -t etx/api-gateway:latest .
```

The frontends are separate images (static SPAs served by nginx). Run these from the repository root:

```bash
docker build -t etx/traveler-web:latest \
  --build-arg VITE_API_BASE_URL=https://api.example.com \
  --build-arg VITE_KEYCLOAK_URL=https://auth.example.com \
  frontend/traveler-web

docker build -t etx/provider-portal:latest \
  --build-arg VITE_API_BASE_URL=https://api.example.com \
  --build-arg VITE_KEYCLOAK_URL=https://auth.example.com \
  frontend/provider-portal

docker build -t etx/admin-portal:latest \
  --build-arg VITE_API_BASE_URL=https://api.example.com \
  --build-arg VITE_KEYCLOAK_URL=https://auth.example.com \
  frontend/admin-portal
```

The compose file can build and run them under the `apps` profile for a full local stack.

> These images and the compose stack are authored but have **not** been executed in the
> current development environment (Docker unavailable). Validate tags and healthchecks in CI
> or on a Docker-capable machine before relying on them.

## Health and observability

- Liveness/readiness: `/actuator/health` (readiness includes DB; exclude when it must not).
- Metrics: `/actuator/prometheus` (Micrometer).
- Tracing: OpenTelemetry bridge on the classpath; export endpoint to be configured.
- Logs: structured, with `correlationId` in MDC; propagate `X-Correlation-Id` at the edge.

## Topology

- Run **≥2 replicas** per stateless service; scale booking-service primarily on request rate
  and DB connections.
- One API gateway in front (`api-gateway`); it terminates TLS and applies rate limits but is
  not a security boundary — services still validate tokens and ownership. Rate limiting uses
  Redis, so Redis is on the gateway's critical path.
- Kafka: replication factor ≥ 3 in production; outbox publisher runs in every instance (its
  work is idempotent) or as a dedicated worker.

## Database changes

- Flyway migrations run on startup (or as a deploy step). Use **expand → migrate → contract**
  for breaking changes so old and new code coexist during rollout.
- Take a backup/snapshot before destructive migrations; test migrations against a production
  copy.

## Release and rollback

1. Build and tag images immutably (git SHA).
2. Run `mvn verify` (unit + integration) in CI; require green.
3. Deploy with a health-gated rolling update; watch error rate and booking-success metrics.
4. Roll back by redeploying the previous image tag; migrations are forward-compatible by
   design (expand/contract) so a rollback does not require a down-migration.

## Disaster recovery

- Automated Postgres backups with point-in-time recovery.
- Kafka topic retention sized for replay windows; consumers are idempotent so replay is safe.
- MinIO buckets versioned; public media can be re-derived from source if needed.

## Not yet in place

- Kubernetes manifests / Helm charts (Compose is sufficient for now).
- Distributed tracing backend and dashboards.
- Automated secrets rotation.

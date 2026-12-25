# Troubleshooting

## Build / environment

**`UnsupportedClassVersionError` or Spring Boot 3 fails to start**
You are on JDK 11 (often the default `JAVA_HOME`). Point `JAVA_HOME` at JDK 17:
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
```

**`JAVA_TOOL_OPTIONS` warnings about `--add-exports=jdk.crypto.cryptoki/...`**
A global env var adds exports that JDK 17 tolerates (it only prints a warning). Harmless; if
it becomes noisy, clear the variable for the shell.

**`mvn verify` fails with "Could not find a valid Docker environment"**
Integration tests use Testcontainers and need Docker. Run `mvn test` for the fast suite or
start Docker. In this environment Docker is unavailable, so `verify` is expected to fail.

## Services

**401/403 on provider or admin endpoints**
- Ensure the token contains the needed role (`PROVIDER`/`ADMIN`) and that the issuer matches
  the configured `issuer-uri`.
- Provider ownership uses the `provider_id` claim; if absent the subject is used, which may
  not match existing data. Set the claim (Keycloak protocol mapper) or fix the data.

**409 `CAPACITY_UNAVAILABLE` under load**
Working as intended: the atomic capacity update rejected the booking because the schedule is
full (or not `OPEN`). Retry a different schedule; do not retry blindly against the same one.

**Duplicate bookings despite retries**
Send an `Idempotency-Key` header on `POST /bookings`. Without it, each call is a new booking.

**Booking stuck in `PENDING_PAYMENT`**
Payment was never verified, so the hold will expire via the scheduled expiry job and release
capacity. To confirm, call `POST /api/v1/internal/bookings/{id}/confirm` with a `SERVICE`
token (this is what the payment-service will do after a verified webhook).

**Events not appearing on Kafka**
Check the `outbox_event` table for unpublished rows and that the outbox publisher is enabled
(`etx.outbox.publisher.enabled`, disabled in tests). Publishing is poll-based, so allow a
short delay.

## Database

**`Schema-validation: missing table/column` on startup**
Hibernate runs `ddl-auto=validate`. Add a Flyway migration rather than changing `ddl-auto`.

**Flyway checksum mismatch**
A previously applied migration file was edited. Never edit applied migrations; add a new one.
For local dev, recreate the database volume.

## Frontend

**API calls 404/CORS**
Check `VITE_API_BASE_URL` in `frontend/traveler-web/.env`. Ensure the target service is
running and that the browser origin is allowed.

**Blank page after install**
Run `npm run typecheck` and `npm run build` to surface TypeScript errors.

## Infrastructure

**Kafka unreachable from the host but reachable in Docker (or vice versa)**
The broker advertises two listeners: `INTERNAL` (`kafka:9092`) for containers and `EXTERNAL`
(`localhost:29092`) for the host. Use the right one for your context.

**Keycloak realm not imported**
It imports on first startup only. Recreate the container (empty volume) or import manually
from `infra/keycloak/realm-export.json`.

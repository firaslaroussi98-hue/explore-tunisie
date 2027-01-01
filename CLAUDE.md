# Explore Tunisia

Tourism marketplace. Full requirements: [docs/BRIEF.md](docs/BRIEF.md) (read it before planning; the
frontend is React, not Angular). Decisions: [docs/adr/](docs/adr/). State of work:
[docs/roadmap.md](docs/roadmap.md).

## Layout

- `backend/`: Maven, package `tn.exploretunisia`. `libs/etx-commons` (errors, security, outbox: never
  domain classes), `libs/etx-production` (refuses unsafe settings), `libs/etx-test-support`, `services/*` (six services with a database, `assistant-service` and `api-gateway`).
- `frontend/`: npm workspace. `traveler-web` (public, server-rendered), `backoffice` (providers
  and staff), `shared` (API client, generated types, session), `e2e` (Playwright).
- `infra/docker-compose`, `infra/keycloak` (realm, demo users), `infra/observability` (dashboard, alarms).
- `load/`: load, stress and failure tests.

## Commands

Needs JDK 25, Maven 3.9+, Node 24+, Docker. If `JAVA_HOME` is older, set it to a JDK 25 first.

```bash
# Infrastructure only (from infra/docker-compose)
docker compose up -d --wait
# Everything, on http://localhost:8080
docker compose --profile apps up -d --build --wait

# Backend (from backend)
mvn test                                        # unit, web, architecture; no Docker
mvn verify -Dexcluded.groups=                   # and *IT, with Testcontainers
mvn -pl services/booking-service -am test       # one service
mvn -pl services/catalog-service -am package    # then: java -jar services/.../target/*.jar

# Frontend (from frontend)
npm ci
npm run dev                                     # public site on 3000; open it through 8080
npm run dev -w backoffice                       # 3001, at http://localhost:8080/backoffice/
npm run lint && npm run typecheck && npm test && npm run build
npm run e2e                                     # against a running system
npm run api:types -- --fetch                    # after an API change, with the services running
```

Without Docker, `*IT` can use existing servers: `ETX_TEST_PG=localhost:5432`
`ETX_TEST_KAFKA=localhost:9092` `ETX_TEST_S3=localhost:8333`
`ETX_TEST_IMAGES=localhost:8088` `ETX_TEST_KEYCLOAK=localhost:8081`
`ETX_TEST_VALKEY=localhost:6379` `ETX_TEST_CLAMAV=localhost:3310`. Stop running services first: they share the consumer groups.

Demo users (development realm): `traveler1`, `provider1`, `moderator1`, `support1`, `finance1`, `admin1`,
`superadmin1`, password
`dev-password`. Staff must set up two-factor authentication at their first login.

## Working rules

1. Never delete or overwrite the owner's work without explaining it and getting approval. Work on a
   branch, commit small steps. Push only to `firaslaroussi98-hue/explore-tunisie`, with that account.
2. For each milestone: inspect, plan, wait for approval, build in small slices, verify.
3. Write the failing test first for booking, payment, permissions and events.
4. Done means the build and tests ran and passed. Show the command and the end of its output. Say what
   was not run.
5. Open new pages in a browser at 360 px and 1280 px, in French and Arabic.
6. Before finishing a milestone, a fresh subagent reviews the changes against the brief for
   correctness and security only. Then fix the real problems.
7. Ask about anything affecting money, security, personal data or service boundaries. For small
   reversible choices, decide and record it in an ADR.
8. Unfinished code must fail clearly. Never fake success or invent an external API.
9. Never edit a merged migration. Keep documentation true to the code.

## Easy to get wrong

- Money is a `BIGINT` in millimes (1 TND = 1000). Never `double`, never a decimal in JSON.
- Every endpoint is denied until it is listed in the service's `EndpointRules`; a test checks it.
- Someone else's object returns 404. Errors are RFC 9457 with a stable `code`.
- Tokens stay in the gateway session. Nothing goes in browser storage; ESLint refuses it.
- A staff decision calls `AuditRecorder.record` in its transaction. The service needs an `audit_log` table.
- Events are published only through the outbox. Never call an external system inside a transaction.
- Never edit `frontend/shared/api/schema`: it is generated from `frontend/api/*.json`.
- All traveler texts exist in `fr`, `ar` and `en`. Use CSS logical properties (`ms-`, `text-start`).
- Reload lazy collections inside the transaction: entities are read after it closes.

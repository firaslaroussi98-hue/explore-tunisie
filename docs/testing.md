# Testing strategy

## Layers

| Layer | Tools | Runs in | Requires Docker |
| --- | --- | --- | --- |
| Domain unit tests | JUnit 5 + AssertJ | `mvn test` | No |
| Application/service tests | JUnit 5 + Mockito | `mvn test` | No |
| Web slice tests | `@WebMvcTest` + MockMvc | `mvn test` | No |
| Integration tests | `@SpringBootTest` + Testcontainers | `mvn verify` | **Yes** |
| Architecture tests | ArchUnit (domain isolation + payment ports) | `mvn test` | No |
| Frontend unit/component | Vitest + React Testing Library | `npm test` | No |

Integration tests are named `*IT` and tagged `integration`. They are excluded from
`mvn test` (`<excludedGroups>integration</excludedGroups>`) and bound to the failsafe plugin,
so they only run during `mvn verify`.

## Current coverage

- `ActivityTest` — activity aggregate rules and status transitions.
- `ActivityPublicControllerTest` — public search/detail web slice.
- `BookingTest` — booking status state machine.
- `BookingServiceTest` — service orchestration with mocks.
- `PaymentTest` — payment/refund state invariants (verified-success only, no resurrection).
- `BookingEventConsumerTest` — payment consumes booking events without trusting redirects.
- `BookingConcurrencyIT` — integration: many concurrent bookings never oversell
  (Testcontainers Postgres). **Authored; runs in CI where Docker is available.**
- `HexagonalArchitectureTest` (catalog, booking, identity, payment) — domain isolation;
  payment additionally forbids `application -> adapter` dependencies.
- `ActivityCard.test.tsx` — frontend component rendering/formatting.

Executed and passing in this development environment: backend `mvn test` (37 tests across the
reactor) and frontend typecheck + build + Vitest (1 test).

## Commands

```bash
# Backend
cd backend
mvn test                        # fast unit + slice + architecture tests
mvn verify                      # + integration tests (Docker required)
mvn -pl services/booking-service -am verify   # one module

# Frontend
cd frontend/traveler-web
npm run typecheck
npm test
npm run build
```

## Conventions

- Arrange/Act/Assert; one behavior per test; descriptive method names.
- Unit tests never touch the network, DB or Kafka.
- Web-slice tests disable security (`etx.security.enabled=false`) and the outbox publisher.
- Integration tests use Testcontainers so they validate real SQL (constraints, atomic
  capacity updates) rather than mocks — this is where oversell and migration bugs are caught.
- New invariants (constraints, state transitions) must come with a test that would fail if
  the invariant were removed.

## Not yet automated

- Contract tests between services (planned; see roadmap).
- End-to-end browser tests for the full booking→payment flow (planned).

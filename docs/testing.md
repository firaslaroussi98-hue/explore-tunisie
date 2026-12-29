# Testing

| What | Where | Command | Docker |
| --- | --- | --- | --- |
| Rules, services, web layer | `*Test` | `mvn test` | No |
| Package structure (ArchUnit) | `HexagonalArchitectureTest` | `mvn test` | No |
| Every endpoint has an access rule | `EndpointRulesTest`, one per service | `mvn test` | No |
| Login, CSRF, token forwarding | `GatewaySecurityTest` | `mvn test` | No |
| Real PostgreSQL, Kafka, storage, imgproxy and Keycloak | `*IT` | `mvn verify -Dexcluded.groups=` | Yes |
| React code | `*.test.ts(x)` | `npm test` | No |
| Whole system in a browser | `frontend/e2e` | `npm run e2e` | System running |
| Many people at once, and each part stopped in turn | [load/README.md](../load/README.md) | k6, `node load/failures.mjs` | System running |

- `LoginKeysTest`: a login is still known while Keycloak restarts, no key is trusted for more than ten minutes without it, and forged or
  ended logins are always refused.
- `BookingConcurrencyIT`: 50 requests for the last place, exactly one succeeds; the same request sent
  20 times creates one booking; the end of the hold, a payment and a cancellation at the same moment leave the
  places right.
- `BookingRulesIT`, `SessionRulesIT`: every rule of ADR-0020. `BookingHttpIT`: the same through HTTP, with roles.
- `BookingRulesMigrationIT`: bookings from before the rules keep their people.
- `ProviderAnnouncementMigrationIT`: providers approved before the other services listened are announced again.
- `PaymentFlowIT`: messages that are repeated, lost, forged or wrong; no answer, then asking again; two successful attempts and
  one refund; late money; refunds sent once by two servers. A scripted company plays each case.
- `CancellationIT`: every policy at its exact deadline, cancelling twice, traveler and provider at the same moment, support.
- `EarningsIT`: what the provider is owed, a repeated event, a part that the company cannot return, payouts and their reversal.
- `PaymentHttpIT`: the same through HTTP, with roles, and finance without the name of who paid.
- `AttemptMigrationIT`: payments from before the attempts keep what was paid.
- `NotificationServiceIT`: a mail server that is down, then up; two servers sending at once; an event delivered twice; one reminder, and
  none for a cancelled booking. `KeycloakContactsIT`: only a verified address, from a real Keycloak.
- `ReviewServiceIT`: who can review and until when, two requests at once, answers, reports and staff decisions with their audit log, and what
  each person can see. `review.spec.ts` moves a paid session into the past in the database (container in `E2E_POSTGRES`).
- `FailedEventsContract`, `AuditLogContract`: the same checks in every service that has them. `ProviderEventsIT`: a real event that fails,
  waits, and is handled again once.
- `ManagedPlacesIT`: an old version changes nothing, a place disappears on the day it ends, and a new name is found by the search.
- `AccountsIT`: a real Keycloak; a blocked account keeps its data, and nobody of the staff can be blocked. `admin.spec.ts` puts a broken
  event into the database.
- `AccountClosingIT`: a real Keycloak; what keeps an account open, closing, restoring, erasing. `CustomerClosingIT`: bookings and payments of a
  closed account, also when they arrive at the same moment. `account.spec.ts` does it in the browser, with the new password and email.
- `HistoryContract`: every service keeps the earlier version of a record without personal details, and nobody can change it.
- `DatesInDoubtIT`: who paid hears once of a suspension and of its end, also when the payment arrives later.
- `PayoutAccountIT`, `BankAccountTest`: nothing readable in the database, only finance opens, a wrong digit is refused, a changed account stops a transfer.
  `StatementWriterTest`: no text of a stranger becomes a formula.
- `DestinationPhotoIT`: who may add one, what is refused, and what travelers see. `provider.spec.ts`: a new name, and closing a provider account.
- `EuroRateIT`, `e2e/euros.spec.ts`: who may enter the euro rate, an unusual one, and when it is too old.
- `ReferralIT`, `PartnersClosedTest`, `e2e/hotel-link.spec.ts`: which hotel a booking counts for, the question before the cookie, and nothing at all while partners are closed.
  The browser tests of hotels need `PARTNERS_ENABLED=true`.
- `partner.spec.ts`: a hotel asks, is refused, accepted, earns its share and is paid; every page of that path is checked for accessibility.
- `PartnerEarningsIT`: when a hotel earns its share, what it may see, payouts, and its bank details.
- `BookingFiguresIT`: the figures of a provider and the suspended dates.
- `BookingRulesIT`, `e2e/trips.spec.ts`: trips with nights, the licence, the last moment to book and pickup.
- `ProviderApplicationIT`: a document of another size, another type or another person is refused.
- `ActivityReviewIT`: an edit stays invisible until it is approved, and only the version that was read can be.
- `ActivityPhotoIT`: a public copy has no place and no name, and an unsigned address is refused.
- `RevisionMigrationIT`: activities from before the versions keep their content and are found by the search.
- `ActivitySearchIT`: accents, Arabic spellings, typing mistakes, every filter, and days in Tunisian time.
- `SessionAvailabilityIT`: every change of the free places is announced once and in order, also with ten
  bookings at the same time.
- `ProductionCheckTest`: no program starts in production with a development value. `GatewayValkeyIT`: the limits of each visitor, in a real Valkey.
- `ClamAvScannerTest`, `ProviderApplicationIT`, `ActivityPhotoIT`: an infected file is refused, by a real scanner.
- `security.spec.ts`: the pages work under the strict browser rules, a script from outside does not run, no other site can show ours in a frame.
- The pipeline runs the booking race, a busy moment, a storm of visitors and the failure tests on each push, then looks for known vulnerabilities in
  our libraries and images, and reads our code for dangerous patterns. Any finding fails it. The browser tests, the load and failure tests, and the scan of the images each
  have a computer of their own, at the same time.
- Measured on 27 December 2026 on the machine of the pipeline, where the whole system and the test shared four processors: 20 pages a second for a
  minute, no failure, 95 % of the answers within 22 ms. A storm that grows to 300 pages a second: 6.6 % were told to come back, 95 % answered within
  1.0 s, nothing broke, and 15 seconds later all was normal. 30 people for 20 places: exactly 20 bookings. Each of the 15 parts of the
  system was stopped in turn: clean answers, and recovery without help.
- The browser tests run at 360 px and 1280 px, in the three languages, and include the axe
  accessibility checks.
- Loading speed is measured by hand, not in CI. On 26 December 2026, simulating a mid-range phone
  (1.6 Mbit/s, 150 ms, a processor four times slower), the largest element of the search, destination and
  activity pages appeared after 1.8 to 2.4 s (nine visits each), and that of the home and map pages after 1.6
  to 2.3 s (three visits each). The target is below 2.5 s. The layout moved by at most 0.013 (target: below
  0.1). A single visit right after a start can be slower.
- Without Docker, `*IT` can use existing servers: set `ETX_TEST_PG`, `ETX_TEST_KAFKA`,
  `ETX_TEST_S3`, `ETX_TEST_IMAGES`, `ETX_TEST_KEYCLOAK`, `ETX_TEST_VALKEY` and `ETX_TEST_CLAMAV` to `host:port`. Each run creates its own databases. Stop running services first, because they would take
  the test's messages from the shared consumer groups.
- Web tests load the real security configuration. Do not switch it off in a test.
- A new rule or constraint comes with a test that fails without it.

The tests the brief requires, and their milestones, are at the end of its section 8.

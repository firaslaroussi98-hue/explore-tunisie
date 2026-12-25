# Roadmap

Status legend: **Done** (implemented and verified) · **Authored** (written, not executed here)
· **Planned**.

## Increment 1 — Foundation + Catalog + Booking core + frontend scaffold

- **Done** Monorepo split into `backend/` + `frontend/`, parent POM at
  `backend/pom.xml`, `backend/libs/etx-commons` primitives, CI workflow.
- **Done** catalog-service: activities/categories/destinations, moderation state machine,
  public search, outbox, Flyway schema + seed, unit + web-slice tests.
- **Done** booking-service: schedules with oversell-proof capacity, bookings with holds,
  cancellation/completion, internal confirm boundary, outbox, Flyway schema, unit tests.
- **Authored** `BookingConcurrencyIT` (Testcontainers) and the Compose infrastructure
  (Postgres, Kafka, MinIO, Keycloak, Redis), Keycloak realm export, service Dockerfiles.
- **Done** traveler-web scaffold: search, detail, i18n (EN/FR/AR, RTL), API client,
  TanStack Query hooks; typecheck + build + one Vitest test pass.

## Increment 2 — Identity + Payments

- **Done** identity-service: user profiles, provider profiles, verification workflow,
  `provider.verified.v1`, `provider.verification.rejected.v1`.
- **Done** payment-service: payment intents, **verified** provider webhooks
  (signature-checked, duplicate-safe), refunds, reconciliation, idempotency, expiry job.
  Wire `payment.succeeded.v1` → booking internal confirm; `booking.cancelled.v1` and
  `booking.refund-required.v1` → `refund.requested.v1`.
- **Done** API gateway: routing, edge JWT validation, Redis rate limiting, correlation ids,
  CORS. The payment adapter is a dev-only sandbox; production needs a verified adapter
  (ADR-0008).
- **Authored** identity/payment/gateway Dockerfiles and Compose services; not executed here
  because Docker is unavailable.

## Increment 3 — Reviews + Notifications

- **Done** review-service: eligibility from `booking.completed.v1`, one review per booking,
  moderation and content reports, comprehensive unit and web-slice tests.
- **Done** notification-service: email/in-app with delivery tracking and retries, mock email
  sender, event consumers for booking and payment events, scheduled retry jobs.
- **Authored** ReviewServiceIT and NotificationServiceIT (Testcontainers) for Kafka and PostgreSQL
  integration verification.

## Increment 4 — Provider and admin portals

- **Done** provider web app: activity management, media upload, schedule and pricing management,
  bookings, analytics, validation tests.
- **Done** admin web app: provider verification, activity moderation, support and refunds,
  review moderation, reference-data management, audit log, role and permission tests.
- **Done** traveler web app updates: reviews, booking cards, i18n and accessibility tests.

## Cross-cutting (scheduled alongside the above)

- **Done** Bounded retries + `<topic>.DLT` handling for booking/payment consumers.
- **Planned** A shared consumer deduplication store (current consumers are idempotent by
  state, but do not persist processed `eventId`s).
- **Planned** Contract testing between services; end-to-end browser tests.
- **Planned** OpenTelemetry export, dashboards and alerting; SLOs for booking success rate.
- **Planned** Presigned uploads for private provider documents; media processing/thumbnails.
- **Planned** Search relevance work (full-text/trigram ranking, recommendations).

## Explicitly deferred

Social feed, short-form video, AI itinerary planning, loyalty points, coupons, gift cards,
group/multi-party bookings, and expansion beyond the initial destination set.

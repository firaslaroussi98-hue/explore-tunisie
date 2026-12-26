# Domain model

The main entities of each service.

## catalog-service (`catalog_db`)

```
Category 1───* Activity *───1 Destination
                   │
                   ├──* ActivityRevision      (one version, as written by the provider)
                   ├──* ActivityPhoto         (metadata of a stored file)
                   └──* ActivityStatusHistory (who did what, and why)
```

- **Activity** (aggregate root): the public state, copied from the last approved version, and the status.
  Before the first approval it only holds the category and destination.
- **ActivityRevision**: status (`DRAFT`, `PENDING_REVIEW`, `REJECTED`, `APPROVED`), reason of the decision, and
  the content as JSON: texts per language with one original, category, destination, duration, group size, price,
  position, cancellation policy, spoken languages, tags, photos in order. At most one is open per activity.
  See [ADR-0016](adr/0016-activity-versions.md).
- **ActivityPhoto**: status, storage keys, MIME type, size. The first photo of a version is its cover.
- **Category**: code (unique), localized names (EN/FR/AR), sortOrder, active. Reference data.
- **Destination**: slug (unique), localized names and summaries, countryCode, region, lat/lng, active.
- **ActivityStatusHistory**: action, from/to status, changedBy, reason, changedAt.

## booking-service (`booking_db`)

```
ActivitySchedule (capacity owner)
        │ 1
        │
        * Booking ──* BookingStatusHistory
             └──1 BookingCancellation

ActivityCopy, ProviderCopy (from events)
```

- **ActivitySchedule**: one session. activityId, providerId, startAt, endAt, bookingClosesAt (12 h before the
  start), capacity, reserved, an optional lower price, status `OPEN`, `CLOSED` or `CANCELLED`. `reserved` is only
  mutated through atomic SQL (`reserveCapacity` / `releaseCapacity`). Constraints: `0 ≤ reserved ≤ capacity`,
  `capacity > 0`, `end_at > start_at`.
- **Booking** (aggregate root): scheduleId, activityId, providerId, customerId, adults, children, contact name
  and phone of the person who books, status, holdExpiresAt, idempotencyKey (unique per customer), version, and
  **snapshots** of title, time, unit price, total and cancellation policy, which never change.
- **ActivityCopy**, **ProviderCopy**: what catalog-service and identity-service last announced, with the version
  of the event. An activity can be booked only while it is published and its provider active.
- **BookingStatusHistory**: from/to status, changedBy, reason, changedAt.
- **BookingCancellation**: requestedBy, reason, cancelledAt (one per booking).

## Conventions (all services)

- UUID identifiers; timestamps are `Instant` stored as `TIMESTAMPTZ` in UTC.
- Money is a `BIGINT` in minor units (1 TND = 1000 millimes) with an ISO 4217 code.
- Flyway migrations; Hibernate `ddl-auto=validate` (never `update`).
- Optimistic locking via `@Version` on aggregate roots that are edited (not on capacity,
  which uses a stronger conditional update).
- Every mutable aggregate change is recorded with an audit/history row and, where relevant,
  an outbox event.

## identity-service (`identity_db`) - implemented

- `UserProfile`: local projection of a Keycloak subject (display name, language).
- `ProviderProfile`: business name, contact, address, optional description, status
  (`APPLICANT`, `ACTIVE`, `SUSPENDED`).
- `ProviderApplication`: status, sea activities or not, reason of the decision. One open per provider.
- `ProviderDocument`: type, status, storage keys, MIME type, size. The file is in the private storage.
- `OutboxEvent`: transactional outbox.

## payment-service (`payment_db`) - implemented

- `Payment`: booking id, customer id, amount/currency, status, provider reference,
  checkout URL, idempotency key, expiry, optimistic version.
- `PaymentAttempt`: audit row per checkout attempt (initiated/failed).
- `Refund`: payment id, amount/currency, status, reason, provider refund id, idempotency.
- `PaymentWebhookEvent`: unique `(provider, eventId)`, raw payload, processing status.
- `OutboxEvent`: transactional outbox.

## Other services

- **review_db**: reviews, reports, and the bookings that may be reviewed.
- **notification_db**: notifications and their delivery attempts.

## Payment invariants

- Only a verified provider webhook may reach `SUCCEEDED`/`FAILED`.
- Amount and currency in the webhook must match the payment.
- Duplicate webhooks are recorded as duplicates and never re-applied.
- Refund status is independent of booking status; cancellation or a late
  `booking.refund-required.v1` requests a refund, it does not complete one.
- A payment expires no later than the booking hold (`holdExpiresAt`). If a verified success
  still arrives after the hold, booking-service confirms the booking when its places can be taken
  again, and requests a refund otherwise.

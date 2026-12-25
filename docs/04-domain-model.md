# Domain model

The main entities of each service.

## catalog-service (`catalog_db`)

```
Category 1───* Activity *───1 Destination
                   │
                   ├──* ActivityMedia        (metadata of a stored file)
                   ├──* ActivityStatusHistory (moderation audit trail)
                   ├──* languages  (activity_language: LanguageCode)
                   └──* tags       (activity_tag: String)
```

- **Activity** (aggregate root): id, providerId, slug (unique), title, summary, description,
  categoryId, destinationId, status, durationMinutes, min/maxParticipants, priceAmount +
  priceCurrency, meetingPoint, latitude/longitude, cancellationPolicyCode, included/excluded
  items, requirements, languages, tags, createdAt/updatedAt/publishedAt, version.
  A draft may be incomplete; a title, a price and a language are required to submit it.
  Business rules (transitions, price > 0, max ≥ min, currency format, publication
  readiness) live on the entity.
- **Category**: code (unique), localized names (EN/FR/AR), sortOrder, active. Reference data.
- **Destination**: slug (unique), localized names and summaries, countryCode, region, lat/lng, active.
- **ActivityMedia**: objectKey (unique), mediaType (IMAGE/VIDEO), mimeType, sizeBytes,
  sortOrder, visibility (PUBLIC/PRIVATE). The file itself is in object storage (milestone 2).
- **ActivityStatusHistory**: from/to status, changedBy, reason, changedAt.

## booking-service (`booking_db`)

```
ActivitySchedule (capacity owner)
        │ 1
        │
        * Booking ──* BookingParticipant
             ├──* BookingStatusHistory
             └──1 BookingCancellation
```

- **ActivitySchedule**: id, activityId, providerId, activityTitle (snapshot), startAt, endAt,
  capacity, reserved, priceAmount + priceCurrency, status. `reserved` is only mutated through
  atomic SQL (`reserveCapacity` / `releaseCapacity`). Constraints: `0 ≤ reserved ≤ capacity`,
  `capacity > 0`, `end_at > start_at`.
- **Booking** (aggregate root): id, scheduleId, activityId, providerId, customerId,
  activityTitle snapshot, unitPrice snapshot + currency, participantsCount, totalAmount +
  currency, status, holdExpiresAt, idempotencyKey (unique per customer), createdAt/updatedAt,
  version. **Snapshots** guarantee commercial history is immutable.
- **BookingParticipant**: fullName, ageGroup (ADULT/CHILD/INFANT).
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
  still arrives after the hold, booking-service never resurrects the booking; it requests a
  refund instead.

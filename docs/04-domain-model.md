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
- **Category**: code (unique), localized names (EN/FR/AR), sortOrder, validFrom, validTo (empty: no end). Reference data.
- **Region**: slug (unique), localized names and summaries, sortOrder, validFrom, validTo. Public once an activity is published in it.
- **Destination**: slug (unique), localized names and summaries, countryCode, governorate, region, lat/lng, sortOrder, validFrom, validTo. Administrators change
  both; the code and the slug never change.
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
  **snapshots** of title, time, unit price, total, cancellation policy and its deadlines (`72h:100 24h:50`), which never change.
- **ActivityCopy**, **ProviderCopy**: what catalog-service and identity-service last announced, with the version
  of the event. An activity can be booked only while it is published and its provider active.
- **BookingStatusHistory**: from/to status, changedBy, reason, changedAt.
- **BookingCancellation**: who (`TRAVELER`, `PROVIDER`, `SUPPORT`), requestedBy, reason, refundAmount (empty when nobody had
  paid), cancelledAt (one per booking).

## Conventions (all services)

- UUID identifiers; timestamps are `Instant` stored as `TIMESTAMPTZ` in UTC.
- Money is a `BIGINT` in minor units (1 TND = 1000 millimes) with an ISO 4217 code.
- Flyway migrations; Hibernate `ddl-auto=validate` (never `update`).
- Optimistic locking via `@Version` on aggregate roots that are edited (not on capacity,
  which uses a stronger conditional update).
- Every mutable aggregate change is recorded with an audit/history row and, where relevant,
  an outbox event.
- Every service has `audit_log` (what staff decided) and `failed_event` (events it could not handle). All but notification-service
  have `record_history`: each earlier version of a business record, written by a database trigger, without personal details.

## identity-service (`identity_db`) - implemented

- `UserProfile`: local projection of a Keycloak subject (display name, language). `validTo` when its owner closed the account, `erasedAt` once the
  personal details are gone.
- `ProviderProfile`: business name, contact, address, optional description, status
  (`APPLICANT`, `ACTIVE`, `SUSPENDED`).
- `ProviderApplication`: status, sea activities or not, reason of the decision. One open per provider.
- `ProviderDocument`: type, status, storage keys, MIME type, size. The file is in the private storage.
- `AccountBlock`: the last decision about an account that was ever blocked or closed, and whether Keycloak follows it yet.
- `OutboxEvent`: transactional outbox.

## payment-service (`payment_db`) - implemented

- `Payment`: booking id, customer id, amount/currency, status, time limit, commission in percent, and the attempt that paid it.
- `PaymentAttempt`: company, its reference and link, status, when to ask again, and since when finance must look.
- `Refund`: the attempt whose money goes back (one refund at most), amount/currency, reason, status, and whether it must be
  returned by hand.
- `LedgerEntry`: one fact about what a provider is owed: `GROSS`, `REFUND`, `COMMISSION`, `PAYOUT`, `PAYOUT_REVERSED`. Never
  changed or deleted. The balance is the sum.
- `PaymentWebhookEvent`: signed messages, unique by `(provider, eventId)`.
- `OutboxEvent`: transactional outbox.

## Other services

- **review_db**: reviews with the one answer of the provider, reports, and the completed bookings that may be reviewed. **catalog_db** has a copy
  of the ratings, without the words.
- **notification_db**: messages on the site, emails and their state, and a copy of bookings (for the reminder) and of which user is
  which provider. No address, name or phone.

## Payment invariants

- Only the company's answer to our question makes an attempt `SUCCEEDED`, with the same amount, currency and reference.
- A repeated message has no second effect.
- A payment ends with the hold of the booking (`holdExpiresAt`). If money still arrives, booking-service confirms the
  booking when its places can be taken again, and asks for a refund otherwise.
- The money of one attempt goes back once at most, and never more than was agreed.
- A booking adds to the ledger once. A payout is never more than the balance.

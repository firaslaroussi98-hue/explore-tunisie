# Event catalog

## Envelope

Every event is wrapped in `EventEnvelope<T>`
(`tn.exploretunisia.commons.event.EventEnvelope`):

| Field | Description |
| --- | --- |
| `eventId` | UUID, unique per event (consumer deduplication key) |
| `eventType` | e.g. `booking.created.v1` |
| `schemaVersion` | Integer, bumped on breaking payload change |
| `occurredAt` | Instant the fact became true |
| `aggregateId` | Id of the aggregate that changed |
| `aggregateVersion` | Grows with every change |
| `correlationId` | Ties the event to the originating request/trace |
| `payload` | Event-specific, additive-only JSON object |

## Delivery guarantees and rules

- **At-least-once**. Consumers must be **idempotent** (dedupe on `eventId`).
- Producers publish via the **transactional outbox**: the event row is inserted in the same
  transaction as the state change (`shared/outbox`), then a publisher relays it to Kafka.
  A crash between commit and publish never loses the event.
- Payloads are **additive-only** within a major version: add fields, never repurpose or
  remove them. Breaking changes get a new `*.v2` topic.
- No unnecessary personal data in payloads; consumers re-fetch details when needed.

There is one topic per aggregate, with all events of a provider, an activity, a session, a booking, a payment or a review
in order, each with the whole state. The consumer saves the event ID with the effect
(`ProcessedEvents`) and ignores a version older than its own.

## Topics

| Topic | Producer | Payload highlights | Primary consumers |
| --- | --- | --- | --- |
| `catalog.activity.v1` | catalog-service | activityId, providerId, status, title, categoryId, destinationId, duration, group size, price, cancellationPolicy, nights, bookingNoticeHours, pickup (the places offered). Types: `activity.published.v1`, `activity.updated.v1`, `activity.suspended.v1`, `activity.reinstated.v1`, `activity.archived.v1`, always about the approved version; and `activity.rejected.v1`, with only activityId, providerId and the title of the refused version (never the reason) | booking: title, price, policy, and whether it can be booked (ignores a refusal); notification: tells the provider |
| `booking.availability.v1` | booking-service | sessionId, activityId, providerId, startAt, endAt, bookingClosesAt, status, capacity, remaining. Type: `availability.changed.v1`. Never who booked | catalog: date filter |
| `booking.booking.v1` | booking-service | bookingId, scheduleId, activityId, providerId, customerId, status, participantsCount, totalAmount, currency, startAt, endAt, cancellationPolicy, holdExpiresAt, reason, activityTitle, language (of the traveler: `fr`, `ar`, `en`; empty for older bookings), partnerId (the hotel whose link brought it; left out when there is none); when cancelled also cancelledBy and refundAmount (empty when nobody had paid). Types: `booking.created.v1`, `booking.confirmed.v1`, `booking.cancelled.v1`, `booking.expired.v1`, `booking.completed.v1`, `booking.no-show.v1`, `booking.refund-required.v1`; `booking.in-doubt.v1` and `booking.back-on.v1` (paid, and the activity or its provider was suspended, or is back; the booking itself is unchanged). Never the name, the phone or where somebody is fetched | payment: creates the payment, gives money back, what the provider and the hotel are owed; notification: a copy for the reminder, tells the traveler and the provider when confirmed or cancelled, and invites to review when completed; review: completed |
| `payment.payment.v1` | payment-service | paymentId, bookingId, customerId, amount, currency, status, refundId, refundStatus, reason. Types: `payment.succeeded.v1`, `payment.failed.v1` (one attempt; the payment still waits), `payment.expired.v1`, `payment.cancelled.v1`, `payment.reconciliation.required.v1` (finance must look), `refund.requested.v1`, `refund.completed.v1`, `refund.failed.v1` (refused, or outcome unknown) | booking: confirms, or writes the failed attempt in the history; notification: succeeded, failed, refund completed; tells finance of a failed refund and a reconciliation |
| `identity.provider.v1` | identity-service | providerId, userId, businessName, status, staysAllowed (trips with nights). Types: `provider.approved.v1`, `provider.updated.v1`, `provider.suspended.v1`, `provider.reactivated.v1`, `provider.application.rejected.v1`, `provider.application.changes-requested.v1` (never the reason), `provider.erased.v1` (the name is `-`: replace the copy), `provider.closed.v1`, `provider.reopened.v1`, `provider.name-accepted.v1`, `provider.name-refused.v1`, `provider.application.reminder.v1` (the documents of a draft are deleted soon), and the same decisions about trips with nights: `provider.stays-approved.v1`, `provider.stays-rejected.v1`, `provider.stays-changes-requested.v1`, `provider.stays-withdrawn.v1`, `provider.stays-reminder.v1` | catalog: name of the provider, hides the activities of a suspended one; booking: nobody can book with a suspended one; payment: the name for finance; notification: who to tell, and the decisions |
| `identity.partner.v1` | identity-service | partnerId, userId, name, code (of its link; empty before it is accepted), status. Types: `partner.accepted.v1`, `partner.refused.v1`, `partner.suspended.v1` (never the reason), `partner.reactivated.v1`, `partner.closed.v1`, `partner.reopened.v1`, `partner.erased.v1` (the name is `-`: replace the copy) | booking: which code belongs to which hotel, and whether it counts; payment: the name, and erases the bank details; notification: tells the hotel |
| `identity.account.v1` | identity-service | userId, language (of the page), restorableUntil. Types: `account.closed.v1`, `account.restored.v1`, `account.erased.v1`. Never the address or the name | booking: stops new bookings, hides or erases the contact; review: archives, restores or erases the reviews; notification: one last email, and nothing else while it is closed |
| `payment.provider.v1` | payment-service | providerId. Type: `provider.payout-account-changed.v1`. Never the number | notification: tells the provider |
| `payment.partner.v1` | payment-service | partnerId, userId (who changed it). Type: `partner.payout-account-changed.v1`. Never the number | notification: tells the hotel |
| `review.review.v1` | review-service | reviewId, activityId, providerId, activityTitle, rating (empty once archived), status. Types: `review.submitted.v1`, `review.approved.v1`, `review.rejected.v1` (refused, or taken down after a report), `review.deleted.v1` (archived), `review.restored.v1`. Never the words, the booking or the traveler. The answer of a provider is not announced | catalog: ratings; notification: tells the provider when approved |
| `operations.failure.v1` | every service that listens to events | service, topic of the event that was given up; never its content. Type: `event.given-up.v1` | notification: tells the administrators |
| `operations.waiting.v1` | every service with work for the team | names of the kinds of work and how many wait. Type: `work.counted.v1`, every morning | notification: one email a day for each role |

## Consumer expectations

- Treat events as **facts**, not commands. Do not infer a command from an event name.
- On duplicate delivery, re-applying the same state must be a **no-op**.
- Booking confirmation has a single source of truth: booking-service consumes a
  `payment.succeeded.v1`, which payment-service publishes once the payment company confirmed it. A redirect never confirms a booking, and notifications
  never change booking state.
- Failed consumers retry with bounded backoff, then save the event in the table `failed_event` of the consumer, where an administrator
  handles it again or gives up ([ADR-0025](../adr/0025-pages-for-administrators.md)). While the database is unavailable
  they wait instead, because no event could succeed.

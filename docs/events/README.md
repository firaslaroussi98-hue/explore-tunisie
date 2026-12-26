# Event catalog

## Envelope

Every event is wrapped in `EventEnvelope<T>`
(`tn.exploretunisia.commons.event.EventEnvelope`):

| Field | Description |
| --- | --- |
| `eventId` | UUID, unique per event (consumer deduplication key) |
| `eventType` | e.g. `booking.created.v1`; also the topic name, except on aggregate topics (below) |
| `schemaVersion` | Integer, bumped on breaking payload change |
| `occurredAt` | Instant the fact became true |
| `aggregateId` | Id of the aggregate that changed |
| `aggregateVersion` | Grows with every change; only on aggregate topics so far |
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

The brief asks for one topic per aggregate. `identity.provider.v1`, `catalog.activity.v1` and
`booking.availability.v1` work this way: all events of a provider, an activity or a session in order, each with
the whole public state. The consumer saves the event ID with the effect
(`ProcessedEvents`) and ignores a version older than its own. The other aggregates move when their
milestone comes; see [the roadmap](../roadmap.md).

## Topics

| Topic (event type) | Producer | Payload highlights | Primary consumers |
| --- | --- | --- | --- |
| `catalog.activity.v1` | catalog-service | activityId, providerId, status, title, categoryId, destinationId, duration, group size, price, cancellationPolicy. Types: `activity.published.v1`, `activity.updated.v1`, `activity.suspended.v1`, `activity.reinstated.v1`, `activity.archived.v1` (never a draft or a reason) | none yet; booking from milestone 5 |
| `booking.availability.v1` | booking-service | sessionId, activityId, providerId, startAt, endAt, status, capacity, remaining. Type: `availability.changed.v1`. Never who booked | catalog: date filter |
| `booking.created.v1` | booking-service | bookingId, scheduleId, activityId, providerId, customerId, participantsCount, totalAmount, currency, holdExpiresAt, status | payment (create payment with matching expiry), notification |
| `booking.confirmed.v1` | booking-service | bookingId, status | notification, review (eligibility), provider |
| `booking.cancelled.v1` | booking-service | bookingId, reason, status | payment (refund), notification |
| `booking.expired.v1` | booking-service | bookingId, status | notification |
| `booking.completed.v1` | booking-service | bookingId, activityId, customerId, status | review (make reviewable), provider stats |
| `booking.payment-failed.v1` | booking-service | bookingId, status, reason | notification, provider |
| `booking.refund-required.v1` | booking-service | bookingId, status, reason | payment (refund a late verified payment) |
| `payment.succeeded.v1` | payment-service | paymentId, bookingId, amount, currency, status | booking (confirm), notification |
| `payment.failed.v1` | payment-service | paymentId, bookingId, amount, currency, status | booking (fail), notification |
| `payment.expired.v1` | payment-service | paymentId, bookingId, amount, currency, status | notification |
| `payment.reconciliation.required.v1` | payment-service | paymentId, bookingId, reason | operations/alerting |
| `refund.requested.v1` | payment-service | refundId, paymentId, amount, currency, status | notification/admin |
| `refund.completed.v1` | payment-service | refundId, paymentId, amount, currency, status | notification |
| `refund.failed.v1` | payment-service | refundId, paymentId, amount, currency, status | notification/operations |
| `identity.provider.v1` | identity-service | providerId, userId, businessName, status. Types: `provider.approved.v1`, `provider.updated.v1`, `provider.suspended.v1`, `provider.reactivated.v1`, `provider.application.rejected.v1`, `provider.application.changes-requested.v1` (never the reason) | catalog: name of the provider, hides the activities of a suspended one |

## Consumer expectations

- Treat events as **facts**, not commands. Do not infer a command from an event name.
- On duplicate delivery, re-applying the same state must be a **no-op**.
- Booking confirmation has a single source of truth: booking-service consumes a
  **verified** `payment.succeeded.v1`. A redirect never confirms a booking, and notifications
  never change booking state.
- Failed consumers retry with bounded backoff, then publish to `<topic>.DLT`. While the database is unavailable
  they wait instead, because no event could succeed.

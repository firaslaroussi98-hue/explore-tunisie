# Event catalog

## Envelope

Every event is wrapped in `EventEnvelope<T>`
(`tn.exploretunisia.commons.event.EventEnvelope`):

| Field | Description |
| --- | --- |
| `eventId` | UUID, unique per event (consumer deduplication key) |
| `eventType` | e.g. `booking.created.v1` — also the Kafka **topic** name |
| `schemaVersion` | Integer, bumped on breaking payload change |
| `occurredAt` | Instant the fact became true |
| `aggregateId` | Id of the aggregate that changed |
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

The brief asks for one topic per aggregate, `aggregateVersion` in the envelope and stored event IDs in
consumers. None of these exist yet; see [the roadmap](../roadmap.md).

## Topics

| Topic (event type) | Producer | Payload highlights | Primary consumers |
| --- | --- | --- | --- |
| `activity.published.v1` | catalog-service | activityId, providerId, categoryId, destinationId | booking, review/search index (planned) |
| `activity.suspended.v1` | catalog-service | activityId, reason | booking, notification |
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
| `provider.approved.v1`, `provider.reactivated.v1`, `provider.suspended.v1` | identity-service | providerId, userId, businessName, status | catalog and notification (planned) |
| `provider.application.rejected.v1`, `provider.application.changes-requested.v1` | identity-service | providerId, userId, businessName, status; never the reason | notification (planned) |

## Consumer expectations

- Treat events as **facts**, not commands. Do not infer a command from an event name.
- On duplicate delivery, re-applying the same state must be a **no-op**.
- Booking confirmation has a single source of truth: booking-service consumes a
  **verified** `payment.succeeded.v1`. A redirect never confirms a booking, and notifications
  never change booking state.
- Failed consumers retry with bounded backoff, then publish to `<topic>.DLT`.

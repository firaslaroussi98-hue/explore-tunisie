# Service responsibility and dependency map

**impl** = the service exists. Gaps are in [roadmap.md](roadmap.md).

| Service | Responsibility | Database | Publishes | Consumes |
| --- | --- | --- | --- | --- |
| catalog-service **impl** | Activities, categories, destinations, versions and their approval, photos, public search | `catalog_db` | `catalog.activity.v1` | `identity.provider.v1`, `booking.availability.v1` |
| booking-service **impl** | Schedules, capacity, bookings, holds, cancellations, completion | `booking_db` | `booking.availability.v1`, `booking.booking.v1` | `catalog.activity.v1`, `identity.provider.v1`, `payment.succeeded.v1`, `payment.failed.v1` |
| identity-service **impl** | Application user profiles, provider applications and their private documents, provider profiles | `identity_db` | `identity.provider.v1` | — |
| payment-service **impl** | Payment attempts, verified webhooks, refunds, reconciliation, idempotency, expiry | `payment_db` | `payment.succeeded.v1`, `payment.failed.v1`, `payment.expired.v1`, `payment.reconciliation.required.v1`, `refund.requested.v1`, `refund.completed.v1`, `refund.failed.v1` | `booking.booking.v1` |
| review-service **impl** | Reviews, eligibility, moderation, content reports | `review_db` | `review.submitted.v1` | `booking.booking.v1` |
| notification-service **impl** | Emails and in-app notifications with delivery tracking | `notification_db` | — | booking/payment/refund events |
| api-gateway **impl** | Login session, CSRF, routing, rate limiting, correlation IDs | — | — | — |

## Implemented dependencies

No service calls another one over HTTP. booking-service keeps a copy of the public activities and of the
state of their providers, so it can decide alone whether something can be booked
([ADR-0020](adr/0020-booking-rules.md)).

## Ownership rules

- A service never modifies another service's tables.
- `catalog.activity.v1` is owned by catalog-service. The copy in booking-service is never edited there.
- Financial and booking truth is owned by booking-service and payment-service respectively;
  notifications are never a source of truth.

## Shared code policy

`backend/libs/etx-commons` holds only small, stable, domain-free primitives: error
handling, security, the correlation-id filter, `PageResponse`, the `EventEnvelope` and the outbox. No business rules live in shared code, to avoid hidden coupling between
services.

## Payment ownership

Only payment-service may mark a payment `SUCCEEDED` or `FAILED`, and only after verifying a
provider webhook signature. A frontend redirect is never proof of payment. booking-service
reacts to `payment.succeeded.v1` / `payment.failed.v1`; it never calls the payment database.
Refunds are requested by booking cancellation, or by `booking.refund-required.v1` when a
verified payment arrives after the booking can no longer be confirmed (for example, its
hold expired and somebody else took the places). An admin processes the refund through payment-service. The sandbox
adapter is development-only (see [ADR-0008](adr/0008-payment-provider-sandbox.md)).

# Service responsibility and dependency map

**impl** = the service exists. Gaps are in [roadmap.md](roadmap.md).

| Service | Responsibility | Database | Publishes | Consumes |
| --- | --- | --- | --- | --- |
| catalog-service **impl** | Activities, categories, destinations, versions and their approval, photos, public search | `catalog_db` | `catalog.activity.v1` | `identity.provider.v1`, `booking.availability.v1`, `review.review.v1` |
| booking-service **impl** | Schedules, capacity, bookings, holds, cancellations, completion | `booking_db` | `booking.availability.v1`, `booking.booking.v1` | `catalog.activity.v1`, `identity.provider.v1`, `identity.partner.v1`, `identity.account.v1`, `payment.payment.v1` |
| identity-service **impl** | Application user profiles, blocked and closed accounts, provider applications and their private documents, provider profiles, partners (hotels) | `identity_db` | `identity.provider.v1`, `identity.partner.v1`, `identity.account.v1` | — |
| payment-service **impl** | Payment attempts, verified webhooks, refunds, reconciliation, what the site owes each provider and each hotel, and the encrypted bank details | `payment_db` | `payment.payment.v1`, `payment.provider.v1`, `payment.partner.v1` | `booking.booking.v1`, `identity.provider.v1`, `identity.partner.v1` |
| review-service **impl** | Reviews and who may write one, answers, moderation, reports, ratings of providers | `review_db` | `review.review.v1` | `booking.booking.v1`, `identity.account.v1` |
| notification-service **impl** | Emails and in-app notifications with delivery tracking | `notification_db` | — | `booking.booking.v1`, `payment.payment.v1`, `payment.provider.v1`, `payment.partner.v1`, `identity.provider.v1`, `identity.partner.v1`, `identity.account.v1`, `catalog.activity.v1`, `review.review.v1`, `operations.failure.v1`, `operations.waiting.v1` |
| assistant-service **impl** | Sorts a message of a visitor with our own AI model. Keeps nothing | — | — | — |
| api-gateway **impl** | Login session, CSRF, routing, rate limiting, correlation IDs | — | — | — |

## Implemented dependencies

Three services call another over HTTP. assistant-service reads the public lists of regions and destinations from catalog-service, and asks the AI model, which only it can reach
([ADR-0032](adr/0032-the-assistant.md)). When either is down the site offers its normal search. notification-service asks identity-service for the verified address of a person each time it
sends an email ([ADR-0023](adr/0023-notifications.md)). Emails wait while it is down.
identity-service asks booking-service and payment-service whether something is still open before it closes an account
([ADR-0026](adr/0026-end-dates-instead-of-deletion.md)); when one of them is down, nothing is closed. booking-service keeps a copy of the public activities and of the
state of their providers, so it can decide alone whether something can be booked
([ADR-0020](adr/0020-booking-rules.md)). review-service keeps the completed bookings, and catalog-service the ratings
([ADR-0024](adr/0024-reviews.md)).

## Ownership rules

- A service never modifies another service's tables.
- `catalog.activity.v1` is owned by catalog-service. The copy in booking-service is never edited there.
- Financial and booking truth is owned by booking-service and payment-service respectively;
  notifications are never a source of truth.

## Shared code policy

`backend/libs/etx-commons` holds only small, stable, domain-free primitives: error
handling, security, the correlation-id filter, `PageResponse`, the `EventEnvelope`, the outbox, the audit log, the history of records and the failed events. No business rules live in shared code, to avoid hidden coupling between
services.

## Payment ownership

Only payment-service knows whether a payment succeeded, and only because the payment company said so when asked. The return
of the browser proves nothing. booking-service hears of it on `payment.payment.v1`. It asks for a refund with
`booking.refund-required.v1` when the places are gone. payment-service sends refunds by itself; finance staff handle
those that did not work, and a part that the company cannot return. After a cancellation booking-service decides the amount.
payment-service also keeps the account of each provider ([ADR-0022](adr/0022-cancellation-and-earnings.md)) and of each hotel ([ADR-0031](adr/0031-prices-in-euros-and-partners.md)). The simulator is for development only (see [ADR-0021](adr/0021-payment-attempts.md)).

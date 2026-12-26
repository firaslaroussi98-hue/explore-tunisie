# State machines

## Activity lifecycle (catalog-service) — implemented

```
DRAFT ◀──────▶ PENDING_REVIEW ─────────▶ PUBLISHED ◀─────────▶ SUSPENDED
                 │      ▲
                 ▼      │
                 REJECTED ──▶ DRAFT
Every state ──▶ ARCHIVED (final)
```

This is the state of the activity. A published or suspended activity can also have an open version with its own
state: `DRAFT` → `PENDING_REVIEW` → `APPROVED` or `REJECTED`. The activity itself does not change until
approval. The provider can take a waiting version back, or discard it.

Sending a version needs all its facts, one photo and one complete language. The rules are in `Activity`,
`ActivityRevision` and `ActivityStatus`. Every step is written to `activity_status_history`; every change of
the public state emits an event.

## Booking lifecycle (booking-service) — implemented

This is the current behaviour. The brief (section 4) asks for retries during the hold, `NO_SHOW` and
confirmation after expiry; they come with milestone 5.

```
                 reserve capacity
                        │
                        ▼
   ┌─────────────▶ PENDING_PAYMENT ──────────────▶ CONFIRMED ─────▶ COMPLETED
   │                │        │        │                │
   │         (hold     (payment   (hold expires)  (customer cancel)
   │          cancel)   fails)         │                │
   │            │        │             ▼                ▼
   └────────────┘        │          EXPIRED          CANCELLED
                     PAYMENT_FAILED
```

| From | To | Trigger | Capacity |
| --- | --- | --- | --- |
| — | PENDING_PAYMENT | `POST /bookings` reserves capacity atomically | reserved |
| PENDING_PAYMENT | CONFIRMED | `payment.succeeded.v1` (verified webhook) | stays |
| PENDING_PAYMENT | PAYMENT_FAILED | payment failed | released |
| PENDING_PAYMENT | EXPIRED | hold expiry job | released |
| PENDING_PAYMENT | CANCELLED | customer cancels before payment | released |
| CONFIRMED | CANCELLED | customer cancels per policy | released |
| CONFIRMED | COMPLETED | provider marks completed, after the activity ended | stays (historical) |

Rules: transitions are explicit and idempotent (re-applying the same target is a no-op);
capacity is released exactly once, guarded by the prior status; the booking status and the
payment/refund status are **independent** — a booking can be CANCELLED while its refund is
still pending.

Events: `booking.created.v1`, `booking.confirmed.v1`, `booking.cancelled.v1`,
`booking.expired.v1`, `booking.completed.v1`, `booking.payment-failed.v1` and
`booking.refund-required.v1` (payload includes the resulting status).

Late payment rule: if `payment.succeeded.v1` arrives for a booking that is expired, cancelled or
failed, the booking state is **not** resurrected.
booking-service emits `booking.refund-required.v1`; payment-service deduplicates the refund
per booking and leaves it for admin processing. Payment expiry is aligned with the booking's
`holdExpiresAt`, which a checkout can shorten but never extend. That narrows but cannot eliminate this race.

## Payment lifecycle (payment-service) - implemented

```
PENDING -> SUCCEEDED
        -> FAILED
        -> EXPIRED

Refund: REQUESTED -> PROCESSING -> COMPLETED
                           -> FAILED
```
Payment success is set **only** from a verified provider webhook (signature checked,
duplicate-safe). Refunds are modelled separately from cancellation requests.

Only the call that moves a refund to `PROCESSING` contacts the provider. If the provider does not answer
clearly, the refund stays `PROCESSING`: the money may have been sent, so it is neither repeated nor
declared failed.

Events: `payment.succeeded.v1`, `payment.failed.v1`, `payment.expired.v1`,
`refund.requested.v1`, `refund.completed.v1`, `refund.failed.v1`, and
`payment.reconciliation.required.v1` on state/amount conflicts
and refunds with an unknown outcome.
The sandbox adapter is development-only; production needs a verified real adapter.

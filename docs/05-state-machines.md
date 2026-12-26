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

```
PENDING_PAYMENT ─────▶ CONFIRMED ─────▶ COMPLETED
   │        │          ▲       │  └───▶ NO_SHOW
   │        ▼          │       ▼
   │     EXPIRED ──────┘   CANCELLED
   └────────────────────────▲
```

| From | To | Trigger | Places |
| --- | --- | --- | --- |
| none | PENDING_PAYMENT | `POST /bookings`, held for 15 minutes | taken |
| PENDING_PAYMENT | CONFIRMED | `payment.succeeded.v1` (the company confirmed it) | stay |
| PENDING_PAYMENT | EXPIRED | job, when the 15 minutes are over | given back |
| PENDING_PAYMENT | CANCELLED | the traveler gives up, or the provider cancels the session | given back |
| EXPIRED | CONFIRMED | a late `payment.succeeded.v1`, only when the places are still free | taken again |
| CONFIRMED | COMPLETED | the provider, after the end; or a job 24 hours after it | stay |
| CONFIRMED | NO_SHOW | the provider, after the end | stay |
| CONFIRMED | CANCELLED | milestone 7, with its refund; refused until then | given back |

- A failed payment is written in the history and changes nothing else.
- Money for a booking that cannot be confirmed any more: `booking.refund-required.v1`. payment-service gives it
  back once.
- The same change twice does nothing. A handled event is remembered, so its repetition does nothing either.
- The session is locked before its booking, always in this order, so two changes never wait for each other.
- Every change is one event on `booking.booking.v1`; see [the event catalog](events/README.md).

A session is `OPEN`, `CLOSED` (keeps its bookings, takes no more, can reopen) or `CANCELLED` (final, refused
while a paid booking exists).

## Payment lifecycle (payment-service) - implemented

```
Payment:  PENDING -> SUCCEEDED | EXPIRED | CANCELLED
          EXPIRED | CANCELLED -> SUCCEEDED          (late money)

Attempt:  CREATED -> REDIRECTED -> SUCCEEDED | FAILED | EXPIRED | UNKNOWN
          CREATED -> UNKNOWN | FAILED                (no answer | clear refusal at the start)
          anything but SUCCEEDED -> SUCCEEDED        (money always counts)

Refund:   REQUESTED -> PROCESSING -> COMPLETED | FAILED | MANUAL_REQUIRED
          FAILED | MANUAL_REQUIRED -> REQUESTED | COMPLETED   (finance only)
```

- Only the answer of the payment company to our own question ends an attempt, after comparing amount, currency
  and reference. Finance can close one that stays unclear, but never mark it as paid.
- The first attempt that succeeds pays for the booking. Any other one is given back.
- A refund is `PROCESSING` before the company hears of it. No clear answer, or a stop in between, means
  `MANUAL_REQUIRED`: the money may have been sent, so the program never sends it again.
- Whoever changes a payment, an attempt or a refund locks the payment first.
- Every change is one event on `payment.payment.v1`. See [ADR-0021](adr/0021-payment-attempts.md).

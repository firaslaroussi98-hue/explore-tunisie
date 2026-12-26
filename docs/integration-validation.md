# Integration Validation and End-to-End Test Plan

Scenarios to walk through by hand across services. **They have not been run as a whole**, and nobody
can pay on the site yet, so payments are run against the API. `frontend/e2e/booking.spec.ts` covers the steps before the payment.

## 1. End-to-End Booking Flow Test Plan

### Flow Overview

```
[Traveler Web] -> [API Gateway] -> [Catalog Service]
                                -> [Booking Service] (Hold capacity, create PENDING_PAYMENT booking)
                                -> [Payment Service] (Create payment intent, redirect to checkout)
                                -> [Payment Provider / Webhook]
[Payment Service] --(Kafka: payment.succeeded.v1)--> [Booking Service] (Confirm booking)
                                                --> [Notification Service] (Send confirmation email)
                                                --> [Review Service] (Prepare eligibility on completion)
```

### Test Case E2E-001: Happy Path Booking and Payment
1. **Catalog Search**: Traveler retrieves published activities for El Haouaria (`GET /api/v1/activities?destinationId={id}`).
2. **Schedule Selection**: Traveler inspects available schedules (`GET /api/v1/activities/{id}/schedules`).
3. **Hold Creation**: Traveler creates booking for 2 participants with idempotency key (`POST /api/v1/bookings`).
   - Expected: HTTP 201 Created. Status: `PENDING_PAYMENT`. `holdExpiresAt` is set 15 minutes in the future.
   - Schedule `remainingCapacity` decrements by 2.
4. **Checkout Initiation**: Traveler requests checkout session (`POST /api/v1/payments/{paymentId}/checkout`).
   - Expected: HTTP 200 OK with `checkoutUrl`.
5. **Provider Callback**: Payment provider delivers webhook signed with HMAC SHA-256 (`POST /api/v1/webhooks/payments/sandbox`).
   - Expected: HTTP 200 OK. Payment record transitioned to `SUCCEEDED`.
   - `payment.succeeded.v1` event published to Kafka outbox.
6. **Booking Confirmation**: Booking consumer receives `payment.succeeded.v1`.
   - Transitions booking to `CONFIRMED`.
   - Emits `booking.confirmed.v1`.
7. **Traveler Notification**: Notification consumer receives `booking.confirmed.v1`.
   - Delivers booking confirmation email and creates in-app notification record.
8. **Experience Completion**: Schedule date passes, booking marked `COMPLETED`.
   - Emits `booking.completed.v1`.
   - Review service receives event, marks user eligible to submit a review.

### Test Case E2E-002: Hold Expiry and Capacity Restoration
1. Create booking with 2 participants (`POST /api/v1/bookings`).
2. Allow hold window (15 minutes or test-shortened duration) to elapse without payment.
3. Expiry scheduled task executes in booking-service.
4. Verify:
   - Booking status transitioned to `EXPIRED`.
   - Schedule `remainingCapacity` restored by 2.
   - Any late payment callback yields `booking.refund-required.v1` when the places are taken, and confirms the booking otherwise.

### Test Case E2E-003: Concurrent Oversell Prevention
1. Schedule has 2 remaining seats.
2. 5 concurrent requests attempt to book 1 seat each using separate threads.
3. Verify:
   - Exactly 2 requests succeed with HTTP 201.
   - Exactly 3 requests receive HTTP 409 Conflict with code `SCHEDULE_SOLD_OUT`.
   - Remaining capacity reaches exactly 0, never negative.

---

## 2. Payment Webhook Test Scenarios

### Scenario PW-001: Valid Signature and Successful Charge
- **Header**: `X-Sandbox-Signature: sha256=<HMAC-SHA256(secret, payload)>`
- **Payload**:
  ```json
  {
    "eventId": "evt_test_success_1",
    "eventType": "charge.succeeded",
    "providerReference": "ch_123456789",
    "amount": 90000,
    "currency": "TND"
  }
  ```
- **Expected Outcome**: HTTP 200 OK. Outbox event `payment.succeeded.v1` published.

### Scenario PW-002: Tampered Payload / Invalid Signature
- **Header**: `X-Sandbox-Signature: sha256=invalid_hash`
- **Payload**: Valid payload from PW-001.
- **Expected Outcome**: HTTP 401 Unauthorized or HTTP 400 Bad Request. No internal status change. No Kafka events emitted.

### Scenario PW-003: Duplicate Webhook Delivery (Idempotency)
- Webhook from PW-001 is re-delivered 30 seconds later.
- **Expected Outcome**: HTTP 200 OK. Processing short-circuits; duplicate event not recorded; no duplicate Kafka messages published.

### Scenario PW-004: Payment Failure Callback
- **Payload**: `eventType: "charge.failed"`, reason: `"card_declined"`.
- **Expected Outcome**: HTTP 200 OK. Payment marked `FAILED`. Notification sent to traveler to update payment method before hold expires.

---

## 3. Event Flow Verification Matrix

| Event Name | Source Service | Target Service(s) | Verification Assertion |
| --- | --- | --- | --- |
| `activity.published.v1` | catalog-service | search-indexer (future) | Activity visible in public search queries |
| `booking.created.v1` | booking-service | payment-service | Payment record created with matching amount |
| `payment.succeeded.v1` | payment-service | booking-service, notification-service | Booking marked CONFIRMED; confirmation email queued |
| `payment.failed.v1` | payment-service | notification-service | Failure notification email sent to user |
| `booking.confirmed.v1` | booking-service | notification-service | Email sent to traveler and provider |
| `booking.completed.v1` | booking-service | review-service, notification-service | Review eligibility record created; feedback prompt sent |
| `booking.cancelled.v1` | booking-service | payment-service, notification-service | Refund initiated if eligible; cancellation email sent |
| `refund.requested.v1` | booking-service | payment-service | Refund record created in payment_db |
| `refund.succeeded.v1` | payment-service | notification-service | Refund receipt sent to traveler |
| `provider.approved.v1` | identity-service | catalog-service, notification-service | Provider activities eligible for publishing |
| `review.created.v1` | review-service | notification-service | Review enters moderation queue |
| `review.approved.v1` | review-service | catalog-service | Activity rating and review count updated |

---

## 4. Service Communication & Contract Tests

### Synchronous (REST) Boundaries
- **Gateway -> Downstream Services**:
  - Verification: Gateway propagates `X-Correlation-Id` and `Authorization` Bearer token.
  - Gateway returns RFC 9457 problem details upon downstream 4xx/5xx responses.
- **Booking Service -> Catalog Service**:
  - Verification: Read-time price and provider lookup (`GET /api/v1/activities/{id}`). Returns fallback/cached state or fast fails on timeout.
- **Review Service -> Booking Service**:
  - Verification: Verification of booking ownership and completion status before review eligibility confirmation.

### Asynchronous (Kafka) Boundaries
- **Transactional Outbox Pattern**:
  - Verification: Database mutation and outbox record creation occur within the same local ACID transaction.
  - The scheduled outbox publisher reads records and publishes to Kafka with at-least-once guarantee.
- **Consumer Idempotency**:
  - Verification: Replaying message with same `eventId` yields idempotent result without duplicate state mutations.
- **Dead Letter Topic (DLT)**:
  - Verification: Malformed payloads or persistent failures are routed to `<topic>.DLT` after 3 failed retries with exponential backoff.

# REST API

## Conventions

- Base path: `/api/v1`.
- JSON only; UTF-8; fields in `camelCase`.
- Errors use the shared envelope (below); every response carries `X-Correlation-Id`.
- List endpoints return `PageResponse<T>`:
  `{ "items": [...], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3 }`
  (`/categories`, `/destinations` and public schedules return plain arrays).
- Mutating endpoints that are safety-critical accept `Idempotency-Key`.
- Pagination params: `page` (0-based, default `0`) and `size` (default `20`, max `100`).
- OpenAPI/Swagger UI is served by each service at `/swagger-ui.html`.

### Error envelope

```json
{
  "timestamp": "2026-01-01T10:00:00Z",
  "status": 409,
  "error": "Conflict",
  "code": "CAPACITY_UNAVAILABLE",
  "message": "Not enough remaining capacity for the requested participants",
  "path": "/api/v1/bookings",
  "correlationId": "b1c2...",
  "details": [{ "field": "participantsCount", "message": "must be >= 1" }]
}
```

| Status | Meaning |
| --- | --- |
| 400 | Validation error / malformed request |
| 401 | Missing or invalid token |
| 403 | Authenticated but not allowed (role or ownership) |
| 404 | Resource not found (or not visible to the caller) |
| 409 | Conflict: capacity unavailable, illegal state transition, duplicate idempotency key |
| 422 | Semantically invalid but well-formed request |
| 503 | Payment provider not configured / unavailable |
| 500 | Unexpected server error |

## catalog-service (port 8082)

### Public — `/api/v1`

| Method | Path | Description |
| --- | --- | --- |
| GET | `/activities` | Search **published** activities. Query: `categoryId`, `destinationId`, `minPrice`, `maxPrice`, `minParticipants`, `language`, `q`, `page`, `size`. Ordered by `publishedAt` desc. |
| GET | `/activities/{id}` | Published activity detail (includes media and language list). |
| GET | `/categories` | Active categories (localized names). |
| GET | `/destinations` | Active destinations. |
| GET | `/destinations/{slug}` | Destination by slug. |

### Provider — `/api/v1/provider/activities` (role `PROVIDER`, owner-scoped)

| Method | Path | Description |
| --- | --- | --- |
| POST | `/` | Create a `DRAFT` activity for the authenticated provider. `201`. |
| GET | `/` | List the provider's own activities. |
| GET | `/{id}` | Get one of the provider's own activities. |
| PATCH | `/{id}` | Update editable details. |
| POST | `/{id}/submit-review` | `DRAFT`/`REJECTED` → `PENDING_REVIEW`. |
| POST | `/{id}/archive` | Archive the activity. |
| POST | `/{id}/media` | Attach a previously uploaded media object by `objectKey`. `201`. |

The provider identity is derived from the `provider_id` JWT claim (falling back to `sub`).
A provider can only see/modify activities whose `providerId` matches.

### Admin — `/api/v1/admin/activities` (role `ADMIN`)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/{id}` | Inspect any activity, including moderation history. |
| POST | `/{id}/publish` | `PENDING_REVIEW` → `PUBLISHED` (validates publication readiness). |
| POST | `/{id}/reject` | `PENDING_REVIEW` → `REJECTED`, body `{ "reason": "..." }`. |
| POST | `/{id}/suspend` | `PUBLISHED` → `SUSPENDED`, body `{ "reason": "..." }`. |

## booking-service (port 8083)

### Public — `/api/v1`

| Method | Path | Description |
| --- | --- | --- |
| GET | `/activities/{activityId}/schedules` | Upcoming open schedules with remaining capacity. |

### Customer — `/api/v1` (role `TRAVELER`)

| Method | Path | Description |
| --- | --- | --- |
| POST | `/bookings` | Reserve capacity and create a booking with a payment hold. Honours `Idempotency-Key`. `201`. |
| GET | `/bookings/{id}` | Get one of the caller's bookings. |
| GET | `/me/bookings` | List the caller's bookings. |
| POST | `/bookings/{id}/cancellation-requests` | Request cancellation (body optional `{ "reason": "..." }`). |

### Provider — `/api/v1/provider` (role `PROVIDER`, owner-scoped)

| Method | Path | Description |
| --- | --- | --- |
| POST | `/activities/{activityId}/schedules` | Create a schedule (capacity + price) for a published activity; booking-service fetches the activity from catalog to validate and snapshot it. `201`. |
| GET | `/bookings` | List bookings for the authenticated provider. |
| GET | `/bookings/{id}` | Get a booking belonging to the provider. |
| POST | `/bookings/{id}/completion` | `CONFIRMED` → `COMPLETED` after the activity took place. |

### Internal — `/api/v1/internal` (role `SERVICE`; not for end users)

| Method | Path | Description |
| --- | --- | --- |
| POST | `/bookings/{id}/confirm` | Confirm a booking manually/administratively. Normal flow uses `payment.succeeded.v1`; payment-service does not call this endpoint. |

## identity-service (port 8084)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| POST | `/api/v1/users/register` | authenticated | Idempotently create a local profile; subject comes from the JWT, never the body. |
| GET | `/api/v1/me` | any | Current user's profile. |
| PATCH | `/api/v1/me` | any | Update display name/language. |
| GET | `/api/v1/provider/profile` | PROVIDER | Provider profile. |
| POST | `/api/v1/provider/profile` | PROVIDER | Create provider profile. |
| PATCH | `/api/v1/provider/profile` | PROVIDER | Update provider profile. |
| POST | `/api/v1/provider/verifications` | PROVIDER | Submit verification with private document object keys under the caller's prefix. |
| GET | `/api/v1/provider/verifications` | PROVIDER | List own verification submissions. |
| GET | `/api/v1/providers/{id}` | public | Public verified provider summary. |
| GET | `/api/v1/admin/provider-verifications` | ADMIN | List pending verifications. |
| GET | `/api/v1/admin/provider-verifications/{id}` | ADMIN | Verification detail. |
| POST | `/api/v1/admin/provider-verifications/{id}/approve` | ADMIN | Approve and publish `provider.verified.v1`. |
| POST | `/api/v1/admin/provider-verifications/{id}/reject` | ADMIN | Reject with reason, publish `provider.verification.rejected.v1`. |

## payment-service (port 8085)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| GET | `/api/v1/payments/{paymentId}` | owner | Payment for the caller. |
| GET | `/api/v1/payments/by-booking/{bookingId}` | owner | Payment for the caller's booking. |
| GET | `/api/v1/payments/by-booking/{bookingId}/refunds` | owner | Refunds for the caller's booking. |
| GET | `/api/v1/payments/refunds/{refundId}` | owner | One refund belonging to the caller. |
| POST | `/api/v1/payments/{paymentId}/checkout` | owner | Start provider checkout (`returnUrl` optional). `503` when no provider is configured. |
| POST | `/api/v1/webhooks/payments/{provider}` | signature | Raw provider callback. Verified by the adapter; duplicate-safe; never trusts redirects. |
| GET | `/api/v1/admin/refunds?status=REQUESTED` | ADMIN | List refunds by status. |
| POST | `/api/v1/admin/refunds/{refundId}/process` | ADMIN | Process a refund through the configured provider. |

Webhook body and signature are provider-specific. The sandbox adapter expects
`X-Sandbox-Signature: sha256=<hex HMAC-SHA256 of the raw body>` and JSON fields
`eventId`, `eventType`, `providerReference`, `amount`, `currency`.

## review-service (port 8086)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| POST | `/api/v1/reviews` | TRAVELER | Create review for a completed booking (one review per booking). |
| GET | `/api/v1/activities/{activityId}/reviews` | public | Paginated list of approved reviews for an activity. |
| GET | `/api/v1/activities/{activityId}/reviews/summary` | public | Rating breakdown and average score for an activity. |
| POST | `/api/v1/reviews/{id}/report` | authenticated | Report a review for moderation. |
| GET | `/api/v1/admin/reviews?status=PENDING` | ADMIN | Paginated reviews awaiting moderation. |
| POST | `/api/v1/admin/reviews/{id}/approve` | ADMIN | Approve a review and publish `review.approved.v1`. |
| POST | `/api/v1/admin/reviews/{id}/reject` | ADMIN | Reject a review with reason and publish `review.rejected.v1`. |

## notification-service (port 8087)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| GET | `/api/v1/notifications` | authenticated | List in-app notifications for the caller (paged). |
| GET | `/api/v1/notifications/unread-count` | authenticated | Get count of unread notifications for caller badge. |
| PATCH | `/api/v1/notifications/{id}/read` | authenticated | Mark an in-app notification as read. |
| PATCH | `/api/v1/notifications/read-all` | authenticated | Mark all user's notifications as read. |

## Booking request example

```http
POST /api/v1/bookings
Authorization: Bearer <JWT>
Idempotency-Key: 9f1c...
Content-Type: application/json

{
  "scheduleId": "5b2c...",
  "participantsCount": 2,
  "participants": [
    { "fullName": "Amina B.", "ageGroup": "ADULT" },
    { "fullName": "Youssef B.", "ageGroup": "CHILD" }
  ]
}
```

Response `201` includes the snapshotted activity title, unit price, total amount, currency,
status (`PENDING_PAYMENT`) and `holdExpiresAt`.

# REST API

## Conventions

- Base path: `/api/v1`.
- JSON only; UTF-8; fields in `camelCase`.
- Errors are RFC 9457 problems (below); every response carries `X-Correlation-Id`.
- Money is an integer in minor units: `90000` with `TND` is 90 dinars.
- Browsers call the gateway with the session cookie, and `X-XSRF-TOKEN` on writes.
- List endpoints return `PageResponse<T>`:
  `{ "items": [...], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3 }`
  (`/categories`, `/destinations` and schedules return plain arrays).
- Mutating endpoints that are safety-critical accept `Idempotency-Key`.
- Pagination params: `page` (0-based, default `0`) and `size` (default `20`, max `100`).
- OpenAPI/Swagger UI is served by each service at `/swagger-ui.html`.

### Errors

`application/problem+json`. `code` is stable and is what the frontend translates.

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Not enough free places",
  "code": "SCHEDULE_SOLD_OUT"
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
| 503 | Payment provider, login server, file storage or image service unavailable |
| 500 | Unexpected server error |

## catalog-service (port 8082)

### Public — `/api/v1`

| Method | Path | Description |
| --- | --- | --- |
| GET | `/activities` | Search **published** activities. Query: `categoryId`, `regionId`, `destinationId`, `providerId`, `minPrice`, `maxPrice` (millimes), `minDuration`, `maxDuration` (minutes), `people`, `withNights`, `language`, `date` (a day in Tunisia with enough free places), `q` (at most 100 characters), `page`, `size`. With `q` the best match first, otherwise the newest. With the header `X-Visitor-Position: 36.85,11.09` (two decimals at most) only what is within `withinKm` (50; at most 1000), the nearest first, with `distanceKm`. See [ADR-0019](adr/0019-search-and-free-dates.md) and [ADR-0029](adr/0029-all-of-tunisia.md). |
| GET | `/activities/positions` | The same search for a map: `id`, `latitude`, `longitude`, and `ofPlace` when it is only the middle of the destination. At most 5000, no pages. |
| GET | `/activities/{id}` | Published activity detail with its texts per language and photos. |
| GET | `/categories` | Active categories (localized names). |
| GET | `/regions`, `/regions/{slug}` | Regions with a public activity. An empty one is `404`. |
| GET | `/destinations` | Active destinations with their photos, author and licence. |
| GET | `/destinations/{slug}` | Destination by slug. |

### Provider — `/api/v1/provider/activities` (role `PROVIDER`, own activities only)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/` | My activities, with the state of an open version. |
| POST | `/` | Create a draft. Only the category, destination and original language are required. `201`. |
| GET | `/{id}` | The public version (`live`), the open version (`open`), photos and history. |
| PUT | `/{id}` | Save the whole open version. Starts one if there is none. |
| POST | `/{id}/submit-review` | Send the open version to the staff. |
| POST | `/{id}/withdraw` | Take a waiting version back. |
| POST | `/{id}/discard` | Delete the open version of a published activity. |
| POST | `/{id}/archive` | Archive the activity. Final. |
| POST | `/{id}/photos` | Announce `{ contentType, sizeBytes }`; returns an upload link. |
| POST | `/{id}/photos/{photoId}/complete` | Check the uploaded photo; returns the addresses of its copies. |

`PUT` and the actions need the `version` that was read; another one gives `409`
`CONCURRENT_MODIFICATION`. The provider comes from the `provider_id` claim; without it the answer is `403`.

### Staff — `/api/v1/admin/activities` (roles `MODERATOR`, `ADMIN`)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/?status=PENDING_REVIEW` | Activities with a waiting version, oldest first. Also `PUBLISHED`, `SUSPENDED`. |
| GET | `/{id}` | The same detail as for the provider. |
| POST | `/{id}/publish` | Approve the waiting version, `{ version }`. |
| POST | `/{id}/reject` | `{ version, reason }`. The provider reads the reason. |
| POST | `/{id}/suspend` | `{ reason }`. Hides the activity. |
| POST | `/{id}/reinstate` | End the suspension. |

### Categories, regions and destinations: `/api/v1/admin` (role `ADMIN`)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/categories`, `/regions`, `/destinations` | All that have not ended, also those that begin later, with the number of published activities; for a region, whether travelers see it (`shown`). |
| POST | `/categories`, `/regions`, `/destinations` | `{ code, content }` or `{ slug, content }`. `201`. `ADDRESS_TAKEN` when it exists. |
| GET, POST | `/destinations/{id}/photos` | The photos; announce one with `{ contentType, sizeBytes, content }`: `altFr`, `altAr`, `altEn`, `author`, `licence`, `licenceUrl`, `sourceUrl`, `sortOrder`. Returns an upload link. |
| POST | `/destinations/{id}/photos/{photoId}/complete` | Check the uploaded photo and show it. |
| PUT, DELETE | `/destinations/{id}/photos/{photoId}` | `{ version, content }`; take it off the site, into the archive. |
| PUT | `/categories/{id}`, `/regions/{id}`, `/destinations/{id}` | `{ version, content }`: names, summaries, `regionId` and position of a destination (`REGION_UNAVAILABLE` for one that has ended), order, `validFrom` (empty: today), `validTo` (the first day on which it no longer counts; empty: no end). `RECORD_ENDED` once it is in the archive. |

### Archive: `/api/v1/admin/archive` (role `SUPER_ADMIN`)

The same paths exist for what other services keep, see there. A reason is required and goes to the audit log.

| Method | Path | Description |
| --- | --- | --- |
| GET | `/categories`, `/regions`, `/destinations` | What has ended, the latest first. |
| POST | `/categories/{id}/restore`, `/regions/{id}/restore`, `/destinations/{id}/restore` | `{ reason }`. `204`, or `NOT_ENDED`. |

## Every service: `/api/v1/admin` (role `ADMIN`)

`<service>` is for example `catalog-service`.

| Method | Path | Description |
| --- | --- | --- |
| GET | `/audit-log/<service>` | Newest first. Query: `actor`, `action`, `target`, `from`, `to` (days in Tunisia, both included); `afterTime` and `afterId` of the last entry that was read, for the older ones. |
| GET | `/failed-events/<service>` | Events this service could not handle, oldest first. |
| POST | `/failed-events/<service>/{id}/retry` | Handle it again, here only. `204`, or `EVENT_FAILED_AGAIN`. |
| POST | `/failed-events/<service>/{id}/give-up` | `{ reason }`. `204`. |
| GET | `/history/<service>` | `SUPER_ADMIN` only. Earlier versions of records, newest first, not in notification-service. Query: `table`, `record`, `actor`, `from`, `to`. |

## gateway (port 8080)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/login?returnTo=/path` | Start the login. |
| GET | `/api/v1/session` | `{ authenticated, name, roles }`. |
| POST | `/logout` | End the session (form field `_csrf`). |

## booking-service (port 8083)

### Public — `/api/v1`

| Method | Path | Description |
| --- | --- | --- |
| GET | `/activities/{activityId}/schedules` | Sessions that can be booked, with free places and price. At most 200, from the day `from`. |
| GET | `/activities/{activityId}/schedules/{id}` | One of them. |
| GET | `/cancellation-policies` | `[{ policy, steps: [{ hours, percent }] }]`: what comes back until so many hours before the start, for new bookings. A booking has its own `cancellationSteps`. |

### Traveler: `/api/v1` (signed in)

| Method | Path | Description |
| --- | --- | --- |
| POST | `/bookings` | Take places for 15 minutes. `Idempotency-Key` is required. `201`. `partnerCode` (optional) is the code of the hotel link; one that does not count is ignored. |
| GET | `/bookings/{id}` | One of the caller's bookings. `refundIfCancelled` is what comes back now, until `refundFallsAt`. |
| GET | `/me/bookings` | The caller's bookings. |
| POST | `/bookings/{id}/cancellation-requests` | Cancel until the start. `{ "refundAmount": 45500 }` is the amount that was read; not needed for a booking that is not paid. |
| PUT, DELETE | `/bookings/{id}/pickup` | Where I am fetched: `{ "place": "Douz", "minutesBefore": 30, "address": "..." }`, one of the places of the activity. Until booking closes (`pickupOpenUntil`); the booking lists the places (`pickupPlaces`). |

`409` codes when booking: `PRICE_CHANGED` (with `totalAmount`, `totalCurrency`), `POLICY_CHANGED`, `SCHEDULE_SOLD_OUT` (with
`remainingCapacity`), `SESSION_CLOSED`, `ACTIVITY_NOT_AVAILABLE`, `TOO_MANY_UNPAID_BOOKINGS`, `ACCOUNT_CLOSED`,
`IDEMPOTENCY_KEY_REUSED` (same key, other content).

`409` codes when cancelling: `REFUND_CHANGED` (with `refundAmount`, `refundCurrency`; nothing was cancelled), `CANCELLATION_TOO_LATE`,
`BOOKING_INVALID_STATE`.

### Provider: `/api/v1/provider` (role `PROVIDER`, own objects only)

| Method | Path | Description |
| --- | --- | --- |
| POST | `/activities/{activityId}/schedules` | Open a session: `startAt` (time in Tunisia), `capacity`, optional lower `priceAmount`, `repeatWeeks` (0 to 51). All or none. `201`. |
| GET | `/schedules?from=&to=` | Sessions of at most 62 days. |
| GET | `/schedules/{id}` | One session. |
| GET | `/schedules/{id}/bookings` | Its bookings. Name, phone and pickup only once confirmed. |
| PUT | `/schedules/{id}/capacity` | `{ "capacity": 8 }`, not below the places taken. |
| POST | `/schedules/{id}/closing`, `/reopening` | Stop or start taking bookings. |
| POST | `/schedules/{id}/cancellation` | `{ "reason": "..." }`, which travelers read. Cancel the session until its end; everyone who paid gets everything back. |
| GET | `/bookings`, `/bookings/{id}` | Bookings of all sessions. |
| GET | `/bookings/overview` | The next five sessions, and those whose attendance is not noted. |
| GET | `/bookings/months?from=2027-01&to=2027-06` | Bookings, participants, places and cancellations by the month of the outing. At most 24 months; empty ones are left out. |
| POST | `/bookings/{id}/completion`, `/no-show` | After the end of the session. |

### Support: `/api/v1/admin` (roles `SUPPORT`, `ADMIN`)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/bookings/{id}` | One booking by its number, without who made it, and how many paid bookings its session has. |
| POST | `/bookings/{id}/cancellation` | `{ "refund": "BY_RULE", "refundAmount": 22750, "reason": "..." }`, or `FULL`. `refundAmount` is the amount that was shown. |
| POST | `/schedules/{id}/cancellation` | `{ "reason": "..." }`. Everyone who paid gets everything back. `204`. |
| GET | `/schedules/suspended` | Coming sessions that people paid for, whose activity or provider is suspended, or whose provider lost the licence for nights (`suspended`: `ACTIVITY`, `PROVIDER`, `LICENCE`). |

`OWN_BOOKING` (409): somebody else of the team must decide.

## identity-service (port 8084)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| POST | `/api/v1/users/register` | authenticated | Idempotently create a local profile, or answer with it; subject and verified email come from the JWT, never the body. |
| GET | `/internal/contacts/{userId}` | `CONTACT_READER` (notification-service) | Verified address and language. Never routed by the gateway. |
| GET | `/api/v1/me` | any | Current user's profile. |
| PATCH | `/api/v1/me` | any | Update name and language. The name also changes in Keycloak. |
| GET | `/api/v1/me/closure` | authenticated | `{ obstacles, freshLogin, restorableUntil }`: whether the account can be closed now. |
| POST | `/api/v1/me/closure` | authenticated | `{ language }`. Close it. `LOGIN_AGAIN` after five minutes, `ACCOUNT_IN_USE`, `CHECK_UNAVAILABLE` (503). |
| GET | `/api/v1/admin/archive/accounts` | SUPER_ADMIN | Closed accounts, the latest first. |
| POST | `/api/v1/admin/archive/accounts/find` | SUPER_ADMIN | `{ email }`, the whole address of a closed account. |
| POST | `/api/v1/admin/archive/accounts/{id}/restore` | SUPER_ADMIN | `{ reason }`. `204`, `ACCOUNT_NOT_CLOSED`, `ACCOUNT_ERASED`. |
| GET, PATCH | `/api/v1/provider/profile` | PROVIDER | Business profile of an approved provider. A new name becomes `proposedName` until staff decide. |
| GET | `/api/v1/admin/provider-names` | MODERATOR, ADMIN | New names that wait, oldest first. |
| POST | `/api/v1/admin/providers/{id}/name/accept`, `/refuse` | MODERATOR, ADMIN | `{ name }`, with `reason` to refuse. `204`, or `NAME_CHANGED`. |
| GET | `/api/v1/providers/{id}` | public | Name and description of an approved provider. `404` for an applicant or a suspended one. |
| GET | `/api/v1/me/provider-application` | authenticated | My latest application with its documents. |
| PUT | `/api/v1/me/provider-application` | authenticated | Create or change my draft. A new one starts after a rejection. |
| POST | `/api/v1/me/provider-application/documents` | authenticated | Announce `{ type, contentType, sizeBytes }`; returns an upload link for five minutes. |
| POST | `/api/v1/me/provider-application/documents/{id}/complete` | authenticated | Check the uploaded file. |
| DELETE | `/api/v1/me/provider-application/documents/{id}` | authenticated | Remove a document from my draft. |
| POST | `/api/v1/me/provider-application/submit` | authenticated | Send it to the staff. |
| GET, PUT | `/api/v1/provider/stays-application` | PROVIDER | My request to sell trips with nights; `PUT` starts one. Documents and `/submit` work as above. |
| GET | `/api/v1/me/partner-application` | authenticated | My request to become a partner (a hotel), or my partner account with its `code`. 409 `PARTNERS_NOT_OPEN` for a newcomer while partners are closed. |
| PUT | `/api/v1/me/partner-application` | authenticated | Ask, correct a request that waits, or ask again after a refusal. |
| PATCH | `/api/v1/partner/profile` | PARTNER | Change email, phone and address. The name and the number stay as they were checked. |
| GET | `/api/v1/partners/{code}` | public | Only the name of the hotel behind a link. |
| GET | `/api/v1/admin/partners?status=SUBMITTED` | MODERATOR, ADMIN | List, oldest request first. |
| GET | `/api/v1/admin/partners/{id}` | MODERATOR, ADMIN | One partner. |
| POST | `/api/v1/admin/partners/{id}/accept`, `/refuse` | MODERATOR, ADMIN | Decide, body `{ "version": 3 }`, and a `reason` to refuse. |
| POST | `/api/v1/admin/partners/{id}/suspend`, `/reactivate` | MODERATOR, ADMIN | Suspend with a `reason`, or end the suspension. Codes: `PARTNERS_NOT_OPEN`, `ALREADY_PROVIDER`, `ALREADY_PARTNER` (applying as a provider), `PARTNER_STATE_CONFLICT`, `OWN_APPLICATION`. |
| GET | `/api/v1/admin/provider-applications?status=SUBMITTED` | MODERATOR, ADMIN | List, oldest first. |
| GET | `/api/v1/admin/provider-applications/{id}` | MODERATOR, ADMIN | One application. |
| POST | `/api/v1/admin/provider-applications/{id}/documents/{documentId}/link` | MODERATOR, ADMIN | Download link for one minute. Logged. |
| POST | `/api/v1/admin/provider-applications/{id}/approve` | MODERATOR, ADMIN | Approve, body `{ "version": 3 }`. |
| POST | `/api/v1/admin/provider-applications/{id}/reject` | MODERATOR, ADMIN | Reject, body `{ "version": 3, "reason": "..." }`. |
| POST | `/api/v1/admin/provider-applications/{id}/request-changes` | MODERATOR, ADMIN | Send back, body `{ "version": 3, "reason": "..." }`. |
| POST | `/api/v1/admin/providers/{id}/suspend` | MODERATOR, ADMIN | Suspend, body `{ "reason": "..." }`. |
| POST | `/api/v1/admin/providers/{id}/reactivate` | MODERATOR, ADMIN | End a suspension. |
| POST | `/api/v1/admin/providers/{id}/stays/withdraw` | MODERATOR, ADMIN | Take the permission for trips with nights back, body `{ "reason": "..." }`. |
| POST | `/api/v1/admin/users/find` | ADMIN | `{ email }`, the whole address. Answers `{ id }`. |
| GET | `/api/v1/admin/users/{id}` | ADMIN | Address, roles, whether it is blocked or closed, and its provider or partner hotel. |
| POST | `/api/v1/admin/users/{id}/block`, `/unblock` | ADMIN | `{ reason }`. `changing` is true until Keycloak follows. |

Codes: `STAFF_ACCOUNT` (also for oneself), `ACCOUNT_STATE_CONFLICT`, `ACCOUNT_CLOSED`, `LOGIN_SERVER_UNAVAILABLE` (503).

`version` is the one from the application that was read. If it changed since, the answer is `409 CONCURRENT_MODIFICATION`.

## payment-service (port 8085)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| GET | `/api/v1/payments/by-booking/{bookingId}` | owner | The payment of my booking, its newest attempt and its refunds. `404` until payment-service has heard of the booking (a moment). `available` is false when nothing can be paid on this site. |
| POST | `/api/v1/payments/{paymentId}/checkout` | owner | `{"language": "fr"}`. Answers `checkoutUrl`, the page of the payment company; an open one is used again. |
| POST | `/api/v1/payments/{paymentId}/check` | owner | The traveler came back: ask the company now. Same answer as the first. |
| POST | `/api/v1/webhooks/payments/{provider}` | signature | Message of the company, 64 KB at most. `204`, also when repeated; `400` when forged. |
| GET | `/api/v1/admin/payments/to-check` | FINANCE, ADMIN | Payments whose result is not clear. Never who paid. |
| POST | `/api/v1/admin/payments/to-check/{attemptId}/check` | FINANCE, ADMIN | Ask the company again. |
| POST | `/api/v1/admin/payments/to-check/{attemptId}/close` | FINANCE, ADMIN | `{"note": "..."}`: there is no money to keep. |
| GET | `/api/v1/admin/refunds?status=TO_HANDLE` | FINANCE, ADMIN | `TO_HANDLE`, `ON_THE_WAY` or `COMPLETED`. |
| POST | `/api/v1/admin/refunds/{refundId}/send-again` | FINANCE, ADMIN | The money was not sent. |
| POST | `/api/v1/admin/refunds/{refundId}/complete` | FINANCE, ADMIN | `{"note": "..."}`: the money went back. |
| GET | `/api/v1/euro-rate` | public | `{ millimesPerEuro, enteredAt, validUntil }`, or `{}` without a rate of the last 14 days. Only to show about how many euros a price is. |
| GET | `/api/v1/admin/euro-rates` | FINANCE, ADMIN | The rates that were entered, the newest first. |
| POST | `/api/v1/admin/euro-rates` | FINANCE | `{"millimesPerEuro": 3380, "confirmed": false}`. `409 EURO_RATE_UNUSUAL` (with `previous`) when it is more than 10% away from the last one: send it again with `confirmed`. |
| GET | `/api/v1/provider/earnings`, `/entries` | PROVIDER | What the site owes me, and how it came about. |
| GET | `/api/v1/provider/earnings/months?from=&to=` | PROVIDER | Sales, commission and what is earned, by the month of the outing. |
| GET | `/api/v1/provider/earnings/statement?from=&to=&language=` | PROVIDER | Every line of at most 24 months, as CSV. |
| GET, PUT | `/api/v1/provider/payout-account` | PROVIDER | `{ lastDigits, changedAt, freshLogin }`; change it with `{ holder, number }`, a RIB or a Tunisian IBAN. |
| POST | `/api/v1/admin/earnings/{providerId}/payout-account/opening` | FINANCE | `{ holder, iban, version, changedAt }`. In the audit log. |
| GET | `/api/v1/admin/earnings`, `/{providerId}`, `/{providerId}/entries` | FINANCE, ADMIN | The same for each provider. |
| POST | `/api/v1/admin/earnings/{providerId}/payouts` | FINANCE, ADMIN | `{"amount": 40500, "note": "...", "accountVersion": 3}`: money was sent, to the bank details with this version. `Idempotency-Key` is required. `204`. |
| POST | `/api/v1/admin/earnings/payouts/{entryId}/reversal` | FINANCE, ADMIN | `{"note": "..."}`: it was a mistake, or came back. `204`. |
| GET | `/api/v1/partner/earnings`, `/entries` | PARTNER | What the site owes my hotel, and how it came about. A `SHARE` has the activity and the `month`, never the date or the booking. |
| GET | `/api/v1/partner/earnings/months?from=&to=` | PARTNER | `{ month, activityId, activityTitle, earned }` for each month and activity, at most 24 months. |
| GET, PUT | `/api/v1/partner/payout-account` | PARTNER | Like `/provider/payout-account`. |
| GET, POST | `/api/v1/admin/partner-earnings` and what is below it | as for providers | The same addresses as `/api/v1/admin/earnings`, for hotels. |

Codes: `PAYMENT_NOT_OPEN`, `PAYMENT_IN_PROGRESS` (a second attempt could make the traveler pay twice), `TOO_MANY_PAYMENT_ATTEMPTS`,
`PAYMENT_PROVIDER_UNAVAILABLE` (503), `ATTEMPT_ALREADY_CLEAR`, `REFUND_STATE_CONFLICT`, `OWN_PAYMENT`,
`PAYOUT_ABOVE_BALANCE`, `PAYOUT_ALREADY_REVERSED`, `IDEMPOTENCY_KEY_REUSED`, `OWN_EARNINGS`, `LOGIN_AGAIN`,
`INVALID_ACCOUNT_HOLDER`, `INVALID_ACCOUNT_NUMBER`, `PAYOUT_ACCOUNT_CHANGED`.

The simulator signs `X-Sandbox-Signature: t=<seconds>,v1=<hex HMAC-SHA256 of "seconds.body">` over
`{"eventId", "type", "reference", "attemptId"}`. A message older than five minutes is refused.

## review-service (port 8086)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| POST | `/api/v1/reviews` | authenticated | `{ bookingId, rating, comment }` for the caller's completed booking, within 30 days. |
| DELETE | `/api/v1/reviews/{id}` | author | Takes it off the site, into the archive. |
| GET | `/api/v1/bookings/{bookingId}/review` | owner | `{ open, until, review }`. `404` until the booking is completed. |
| GET | `/api/v1/me/reviews` | authenticated | The caller's reviews, without the archived ones. |
| GET | `/api/v1/activities/{id}/reviews`, `/api/v1/providers/{id}/reviews` | public | Approved reviews, newest first. No name: only `outingMonth`. |
| GET | the same with `/summary` | public | `{ averageRating, totalReviews }`; 0 and 0 without reviews. |
| POST | `/api/v1/reviews/{id}/reports` | authenticated | `{ target: REVIEW or REPLY, reason }`. A second time replaces the first reason and waits for a decision again. |
| GET | `/api/v1/provider/reviews` | PROVIDER | Published reviews of the caller's activities, with the state of each answer. |
| GET | `/api/v1/provider/reviews/overview`, `/months?from=&to=` | PROVIDER | Reviews without an answer and the average; both by the month of the outing. |
| POST | `/api/v1/provider/reviews/{id}/reply` | PROVIDER | `{ text }`, once. |
| GET | `/api/v1/admin/reviews/pending`, `/replies/pending`, `/reported` | MODERATOR, ADMIN | What waits for a decision, without author or reporter. |
| POST | `/api/v1/admin/reviews/{id}/moderation`, `/{id}/reply/moderation` | MODERATOR, ADMIN | `{ status: APPROVED or REJECTED, moderatorNotes }`, only while it is `PENDING`. Notes are for staff only. |
| GET | `/api/v1/admin/reviews/refused` | MODERATOR, ADMIN | What was refused or removed, the latest decision first. |
| POST | `/api/v1/admin/reviews/{id}/publication` | MODERATOR, ADMIN | `{ target: REVIEW or REPLY, reason }`: publish it after all. |
| POST | `/api/v1/admin/reviews/{id}/reports/decision` | MODERATOR, ADMIN | `{ target, reportIds, decision: KEEP or REMOVE, moderatorNotes }`, for the listed reports. |
| GET | `/api/v1/admin/archive/reviews` | SUPER_ADMIN | Archived reviews, the latest first. |
| POST | `/api/v1/admin/archive/reviews/{id}/restore` | SUPER_ADMIN | `{ reason }`. `204`, `NOT_ENDED`, `REVIEW_ERASED`, `ACCOUNT_CLOSED`. |

Codes: `REVIEW_WINDOW_CLOSED`, `REVIEW_ALREADY_EXISTS` (also when it is archived), `REVIEW_OWN_ACTIVITY`, `REVIEW_ALREADY_ANSWERED`,
`REVIEW_OWN_DECISION`, `REVIEW_NOTHING_REPORTED`, `REVIEW_STATE_CONFLICT`.

An activity of catalog-service, in the search and on its page, has `rating: { average, count }`, or nothing without reviews.

## notification-service (port 8087)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| GET | `/api/v1/notifications?audience=` | authenticated | The caller's messages (paged): `TRAVELER` (default) for the public site, `PROVIDER` for the back office. Facts, not sentences. |
| GET | `/api/v1/notifications/unread-count?audience=` | authenticated | `{unread}`. |
| GET | `/api/v1/notifications/{id}` | owner | One notification. |
| POST | `/api/v1/notifications/{id}/read` | owner | Mark as read. |
| GET | `/api/v1/admin/failed-emails` | ADMIN | Emails that did not leave, without their text. |
| POST | `/api/v1/admin/failed-emails/{id}/send-again` | ADMIN | `EMAIL_NOT_FAILED`, `EMAIL_TOO_OLD`. |

## assistant-service (port 8089)

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| POST | `/api/v1/assistant/messages` | public | `{ message }`, at most 300 characters. Answers `{ kind: SEARCH, search: { region, destination, category, words, people, maxPrice, date } }` with what was said only, `{ kind: ANSWER, answer }` with the name of one of our answers, or `{ kind: UNKNOWN }`. Never a text. It can take 20 seconds. |

Codes, all 503: `ASSISTANT_OFF`, `ASSISTANT_BUSY`, `ASSISTANT_UNAVAILABLE`. The gateway lets each visitor send six messages at once, then one every ten seconds (429).

## Booking request example

```http
POST /api/v1/bookings
Cookie: __Host-ETX_SESSION=...
X-XSRF-TOKEN: ...
Idempotency-Key: 9f1c...
Content-Type: application/json

{
  "scheduleId": "5b2c...",
  "adults": 1,
  "children": 1,
  "contactName": "Name of the person who books",
  "contactPhone": "+216 00 000 000",
  "totalAmount": 90000,
  "cancellationPolicy": "FLEXIBLE",
  "cancellationSteps": [{ "hours": 24, "percent": 100 }]
}
```

Response `201` includes the snapshotted activity title, unit price, total amount, currency,
status (`PENDING_PAYMENT`) and `holdExpiresAt`.

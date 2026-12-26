# Roadmap

The milestones are defined in section 8 of [the brief](BRIEF.md). One at a time.

| # | Milestone | State |
| --- | --- | --- |
| 1 | Foundation | Done, approved on 2026-12-25 |
| 2 | Providers | Done, approved on 2026-12-26 |
| 3 | Activities | Done, approved on 2026-12-26 |
| 4 | Discovery | Done, approved on 2026-12-26 |
| 5 to 12 | Booking, payment, cancellation, notifications, reviews, back office, hardening, production | Not started |

Parts of later milestones already exist in the backend, from before the brief. They are tested but
incomplete, and no screen uses most of them.

## Known gaps, by the milestone that closes them

**2. Providers.** Nobody decided how long to keep the documents of a draft that is never submitted.
A provider can change the public business name after approval without a new check. Uploaded files are
not scanned for viruses. Providers get no email about a decision.

**3. Activities.** Photos are not scanned for viruses. Providers get no email about a decision. No video.

**4. Discovery.** The date filter finds nothing until providers can create sessions on a screen (milestone 5).
No street map to find a meeting point: the owner decides whether to add one. The photos of El Haouaria are
free ones from Wikimedia Commons until we have our own.

**5. Booking.** `Idempotency-Key` is optional. A failed payment ends the booking instead of allowing a
retry. No check of the total the traveler saw. Booking does not close 12 hours before the start. No
`NO_SHOW`, no automatic completion. **A suspended or archived activity, or one of a suspended
provider, can still be booked** through the
API: booking-service only looks at its own schedules and does not listen to `catalog.activity.v1`. **A session has its own price, which nobody compares with the approved price of the
activity.** The owner must decide whether a session may cost more than what staff approved.

**6. Payment.** The states `REDIRECTED` and `UNKNOWN`, the reconciliation job and the provider ledger do
not exist. Must be solved before a real payment provider is connected:

- Money received after the payment itself expired or failed is not refunded. It only publishes
  `payment.reconciliation.required.v1`, which nothing reads. A late payment is refunded automatically
  only while the payment is still `PENDING`, and then even when places are free.
- Starting a second checkout replaces the reference of the first. Paying the first one then matches no
  payment.
- A refund whose outcome is unknown stays `PROCESSING` until somebody checks it with the provider.

**7. Cancellation.** Always a full refund; the policies are not applied.

**8. Notifications.** No booking email is sent yet: nothing gives the service the address of a user, so
emails are retried and then marked as failed. In-app messages work, in English only. No reminders.

**Events (needed before milestone 5).** Only providers, activities and free places have one ordered topic, a version and stored event
IDs. The others still have one topic per event type, so order between two events of a booking is not
guaranteed.

**11. Hardening.** All requests from the site's server share one rate-limit bucket.

## Before milestone 12, the owner confirms

The merchant contract and foreign cards; whether collecting money for providers is allowed; whether a
category A travel agency licence is required; the INPDP declaration and hosting location; the permits
for maritime activities.

# Roadmap

The milestones are defined in section 8 of [the brief](BRIEF.md). One at a time.

| # | Milestone | State |
| --- | --- | --- |
| 1 | Foundation | Done, approved on 2026-12-25 |
| 2 | Providers | Done, approved on 2026-12-26 |
| 3 | Activities | Done, approved on 2026-12-26 |
| 4 | Discovery | Done, approved on 2026-12-26 |
| 5 | Booking | Done, approved on 2026-12-26 |
| 6 | Payment | Done, approved on 2026-12-26 |
| 7 to 12 | Cancellation, notifications, reviews, back office, hardening, production | Not started |

Parts of later milestones already exist in the backend, from before the brief. They are tested but
incomplete, and no screen uses most of them.

## Known gaps, by the milestone that closes them

**2. Providers.** Nobody decided how long to keep the documents of a draft that is never submitted.
A provider can change the public business name after approval without a new check. Uploaded files are
not scanned for viruses. Providers get no email about a decision.

**3. Activities.** Photos are not scanned for viruses. Providers get no email about a decision. No video.

**4. Discovery.** No street map to find a meeting point: the owner decides whether to add one. The photos of El Haouaria are
free ones from Wikimedia Commons until we have our own.

**5. Booking.** Bookings of an activity that is suspended later stay, and nobody is told. Providers get no message about
a new booking.

**6. Payment.** Only the simulator exists, so nothing can be paid on a real site: the page says so. Finance gets no message
when something needs a decision, only a list. Signed messages are kept without a time limit. What each provider
earned is not written down yet.

**7. Cancellation.** A paid booking, or a session with one, cannot be cancelled. The policies are shown and kept with
each booking, but not applied. Flouci documents no partial refund: two of the three policies need one.

**8. Notifications.** No booking email is sent yet: nothing gives the service the address of a user, so
emails are retried and then marked as failed. In-app messages work, in English only. No reminders.

**Events.** Reviews still have one topic per event type, so their order is not guaranteed.

**11. Hardening.** One account can hold all places of three sessions without paying, again and again. All requests from the site's server share one rate-limit bucket.

## Before milestone 12, the owner confirms

The merchant contract and foreign cards; whether collecting money for providers is allowed; whether a
category A travel agency licence is required; the INPDP declaration and hosting location; the permits
for maritime activities.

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
| 7 | Cancellation | Done, approved on 2026-12-26 |
| 8 | Notifications | Done, approved on 2026-12-26 |
| 9 | Reviews | Done, approved on 2026-12-27 |
| 10a | Back office: administrators | Done, approved on 2026-12-27 |
| 10b | Accounts, archive and history, provider statistics, support list | Done, approved on 2026-12-27 |
| 11, 12 | Hardening, production | Not started |

Parts of later milestones already exist in the backend, from before the brief. They are tested but
incomplete, and no screen uses most of them.

## Known gaps, by the milestone that closes them

**2. Providers.** Nobody decided how long to keep the documents of a draft that is never submitted.
A provider can change the public business name after approval without a new check. Uploaded files are
not scanned for viruses.

**3. Activities.** Photos are not scanned for viruses. No video.

**4. Discovery.** No street map to find a meeting point: the owner decides whether to add one. The photos of El Haouaria are
free ones from Wikimedia Commons until we have our own.

**5. Booking.** Bookings of an activity that is suspended later stay: the provider is told, the travelers are not. Support cancels the dates one by one, from a list.

**6. Payment.** Only the simulator exists, so nothing can be paid on a real site: the page says so. Finance gets no message
when something needs a decision, only a list. Signed messages are kept without a time limit.

**7. Cancellation.** Flouci documents no partial refund, which two of the three policies need: until the owner has an
answer, finance would return such an amount by hand. Transfers to providers are made by hand and their bank details are not
stored.

**8. Notifications.** Emails only reach the test mailbox: a real email company comes with milestone 12. Finance gets no message (milestone 11).

**9. Reviews.** Staff get no message when something waits, only a list. A refusal is final: staff cannot publish a refused review later. Reviews of an activity that is no longer online stay on the page of its provider: the owner decides whether they should.

**10. Back office.** No page for the commission and the cancellation rules: the owner decided to keep them in the configuration. Photos and the
chart of a new destination need a developer. Nobody gets a message when an event or an email fails, only an error in the log (milestone 11).
Erased personal details stay in backups until those expire (milestone 12). The history of changes is never cleaned. A provider cannot close an account alone.
The site shows no address to contact the team: the owner has to give one.

**11. Hardening.** One account can hold all places of three sessions without paying, again and again. All requests from the site's server share one rate-limit bucket.
When a login ends while a page is loading, the gateway can answer 500 ("Session was invalidated") instead of 401.

## Before milestone 12, the owner confirms

The merchant contract and foreign cards; whether collecting money for providers is allowed; whether a
category A travel agency licence is required; the INPDP declaration and hosting location; that personal
details may be kept for a year after an account is closed, and how long bookings and payments must be kept; the permits
for maritime activities.

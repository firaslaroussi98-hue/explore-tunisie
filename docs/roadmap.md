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
| 11a | Security and reliability | Built, waiting for approval |
| 11b | Remaining limits for users and staff | Planned and approved |
| 12 | Production | Not started |

Parts of later milestones already exist in the backend, from before the brief. They are tested but
incomplete, and no screen uses most of them.

## Known gaps, by the milestone that closes them

**2. Providers.** Nobody decided how long to keep the documents of a draft that is never submitted.
A provider can change the public business name after approval without a new check.

**3. Activities.** No video.

**4. Discovery.** No street map to find a meeting point: the owner decides whether to add one. The photos of El Haouaria are
free ones from Wikimedia Commons until we have our own.

**5. Booking.** Bookings of an activity that is suspended later stay: the provider is told, the travelers are not. Support cancels the dates one by one, from a list.

**6. Payment.** Only the simulator exists, so nothing can be paid on a real site: the page says so.  Signed messages are kept without a time limit.

**7. Cancellation.** Flouci documents no partial refund, which two of the three policies need: until the owner has an
answer, finance would return such an amount by hand. Transfers to providers are made by hand and their bank details are not
stored.

**8. Notifications.** Emails only reach the test mailbox: a real email company comes with milestone 12.

**9. Reviews.** Staff get no message when something waits, only a list. A refusal is final: staff cannot publish a refused review later. Reviews of an activity that is no longer online stay on the page of its provider: the owner decides whether they should.

**10. Back office.** No page for the commission and the cancellation rules: the owner decided to keep them in the configuration. Photos and the
chart of a new destination need a developer. Erased personal details stay in backups until those expire (milestone 12). The history of changes is never cleaned, as the owner decided. A provider cannot close an account alone.
The site shows no address to contact the team: the owner has to give one.

**11. Security and reliability.** Nobody from outside the project has tested the security. Inside the server, PostgreSQL, Kafka and Valkey
talk without encryption, and Kafka and Valkey without a password (milestone 12). When the whole server is off, nobody is told: that needs an alarm from
outside (milestone 12). The load was measured on one development computer, not on the future server.

## Before milestone 12, the owner confirms

The merchant contract and foreign cards; whether collecting money for providers is allowed; whether a
category A travel agency licence is required; the INPDP declaration and hosting location; that personal
details may be kept for a year after an account is closed, and how long bookings and payments must be kept; the permits
for maritime activities.

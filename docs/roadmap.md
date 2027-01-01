# Roadmap

The milestones are defined in section 8 of [the brief](BRIEF.md). One at a time. The owner added 12 and 13 on 2026-12-28, so production, which was 12, is now 14.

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
| 11a | Security and reliability | Done, approved on 2026-12-27 |
| 11b | Remaining limits for users and staff | Done, approved on 2026-12-28 |
| 12 | Ready for all of Tunisia: map, regions, trips of several days, pickup, prices in euros, partners | 12a (finding) done, approved on 2026-12-29; 12b-1 (trips with nights and pickup) done, approved on 2026-12-29; 12b-2 (euros and partners) done, approved on 2026-12-29 |
| 13 | AI agent, our own and free for travelers | 13a (an assistant that opens the search or one of our written answers, [ADR-0032](adr/0032-the-assistant.md)) done, approved on 2027-01-01; 13b (planning several days) not started |
| 14 | Production | Not started |

Parts of later milestones already exist in the backend, from before the brief. They are tested but
incomplete, and no screen uses most of them.

## Known gaps, by the milestone that closes them

**3. Activities.** No video.

**4. Discovery.** The photos of El Haouaria are free ones from Wikimedia Commons until an administrator adds our own.

**6. Payment.** Only the simulator exists, so nothing can be paid on a real site: the page says so. Signed messages are kept without a time limit.

**7. Cancellation.** Flouci documents no partial refund, which three of the four policies need: until the owner has an
answer, finance would return such an amount by hand. Transfers to providers are made by hand.

**8. Notifications.** Emails only reach the test mailbox: a real email company comes with milestone 14.

**10. Back office.** No page for the commission and the cancellation rules: the owner decided to keep them in the configuration. The drawn
chart of a new destination needs a developer. Erased personal details stay in backups until those expire (milestone 14). The history of changes is never cleaned, as the owner decided.

**12. All of Tunisia.** A region shows the photo of its first destination that has one. The map is as old as its file (2026-12-27). The site does not know until when a
licence for trips with nights is valid.

**11. The site and the lawyer.** The owner has to give the address to write to, and the name, address and registration of the owner. The terms and the privacy
text are drafts: the [questions for the lawyer](legal-questions.md) are open. Production does not start without either. The key of the bank details cannot be changed
while keeping them.

**11. Security and reliability.** Nobody from outside the project has tested the security. Inside the server, PostgreSQL, Kafka and Valkey
talk without encryption, and Kafka and Valkey without a password (milestone 14). When the whole server is off, nobody is told: that needs an alarm from
outside (milestone 14). The load was measured on one development computer, not on the future server.

## Before milestone 14, the owner confirms

The merchant contract and foreign cards; whether collecting money for providers is allowed; whether a
category A travel agency licence is required; the INPDP declaration and hosting location; that personal
details may be kept for a year after an account is closed, and how long bookings and payments must be kept; the permits
for maritime activities.

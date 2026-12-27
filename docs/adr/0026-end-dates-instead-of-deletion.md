# ADR-0026: Things end on a date instead of being deleted, and can be restored for a year

**Status:** Accepted, 2026-12-27. The owner approved the plan of milestone 10b, asked for end dates and an archive instead of deletion, and
chose the points marked "owner".

## Context

The plan was to erase the data of a traveler who deletes their account. The owner wants to be able to find data again: a record has a
"valid from" and a "valid to", an empty "valid to" means that it has not ended, and removing the date brings the record back.

## Decision

**End dates**

- `valid_from` is set by the system or typed. `valid_to` is empty until the record ends, and may be in the future: it ends when that moment comes.
- What has ended is hidden from everybody except the archive. Nothing is removed at that moment.
- Accounts, reviews, categories and destinations have these dates.

**Closing an account**

- The traveler signs in again at most five minutes before. It is refused while a paid booking is upcoming, a booking waits for payment or a
  refund is open. identity-service asks booking-service and payment-service directly. When one does not answer, nothing is closed (owner).
- A draft or rejected provider application does not prevent it. One that is being checked or was approved does (owner).
- The page says that the account is closed and archived, until when it can be restored, and what is kept after that. It never says "deleted".

**Archive**

- Only the new role `SUPER_ADMIN` opens the archive and restores, with a reason, in the audit log. The owner gives the role in Keycloak (owner).
- One year after the end (`etx.archive.keep-for`) the personal details are erased for good: login, name, phone in bookings, texts of reviews. Bookings,
  payments, the ledger and the audit log stay with only an account number (owner).
- Identity documents of refused applicants and old messages are still deleted after 90 days, as applicants were told (owner).

**History of every change**

- The database itself writes each earlier version of a business record to `record_history`, with the time it was valid from and to and who changed
  it, so no code can forget it. Names, phones, addresses and the words of reviews are left out: the history says that they changed, not what they
  were. Otherwise erasing them after a year would be untrue.

## Consequences

- A lawyer should confirm the period of one year, and the accountant how long bookings and payments are kept.
- Erased data stays in backups until those expire (milestone 14).
- Closing shuts the login at once. If the login server does not answer then, a job does it within seconds of its return.
- Why an application was refused stands with the application only, not in the audit log: it is about a person and must be erasable.
- Closed accounts keep their address: a new account with it needs the old one to be restored or its details erased.
- The databases grow with every change. Nothing removes the history yet.

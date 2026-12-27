# ADR-0023: An email waits until it can be sent, and the address of a person stays in Keycloak

**Status:** Accepted, 2026-12-26. The owner approved the plan of milestone 8, access to the addresses, and what each email says.

## Context

No email about a booking was ever sent: nothing gave notification-service an address. The texts existed in English only,
providers heard nothing, and a switched-off mail server counted as "sent".

## Decision

**Sending**

- An event only stores messages, in one transaction with its ID. A separate job sends the emails, one by one and outside any
  transaction: it claims an email for five minutes, sends it, then marks it.
- When the mail server or identity-service does not answer, the email waits: one minute, then longer, at most an hour. After
  48 hours it is given up and marked as failed. A reminder is given up when the activity starts. A confirmation that waited is
  skipped when the booking has been cancelled in the meantime.
- A crash between sending and marking sends an email twice. The other choice was to lose it.
- `EMAIL_ENABLED=false` marks each email as skipped, never as sent.

**Addresses**

- notification-service asks identity-service each time (`GET /internal/contacts/{userId}`), which reads the verified address
  in Keycloak. It is the only call between two services. A copy would be one more place with addresses, and could be old.
- The endpoint needs the role `CONTACT_READER`, which only the service account of notification-service has. The gateway never
  forwards `/internal`. The address is neither stored nor logged.

**What is said**

- Travelers get an email when a booking is confirmed or cancelled, when a refund is completed, and 24 hours before the start. A
  payment that succeeded or failed is only told on the site.
- Providers get an email for a new or cancelled paid booking and for a decision on their application or activity. It never
  contains the name or phone of a traveler, nor the reason of the staff: it links to the page that shows them.
- An email to a traveler is in the language they booked in. For a provider it is the language of the account, or French.
- On the site a message is stored as facts (type, title, date, amount), and the page writes the words in its own language.

**Reminders**

- notification-service keeps a small copy of each booking, without name or phone. The reminder is taken from it once, and
  the state is checked again just before sending. Who books in the last 24 hours gets none.

## Consequences

- `activity.rejected.v1` is new: until now a refusal was not announced. It carries the title and nothing else of the draft.
- Bookings confirmed before this change get no reminder: their events are not repeated.
- When identity-service is down, emails wait; everything else continues.
- A Keycloak database from before this change does not have the new account: create it again in development, add it by hand
  elsewhere. Until then the emails wait and the log says why.
- Administrators see failed emails since [ADR-0025](0025-pages-for-administrators.md). There is no real email company (milestone 12).

# ADR-0028: Nothing that a visitor, a provider or the team needs is left to a developer or a phone call

**Status:** Accepted, 2026-12-27. The owner approved the plan of milestone 11b with its ten decisions, marked "owner" here.

## Cancellation rules

The rules stay in the configuration of booking-service (owner). Both sites ask for them and make the words from the numbers, so a page can never
promise something else than what is paid back. A booking request carries the numbers that were shown: if the configuration changed meanwhile, it is refused with `POLICY_CHANGED`. A booking shows the rule that was agreed when it was made. Nobody can book while the rules cannot be read.

## Contact, terms, personal data

- The address to write to, the owner and the registration are settings. In production the public site and the emails do not start without them (owner).
- The terms and the privacy text are ours, written from what the system does. They say that they are a draft until `LEGAL_TEXTS_APPROVED` holds the
  day on which the lawyer approved them; production needs that day too. The open questions are in [legal-questions.md](../legal-questions.md).

## Meeting point

A link opens Google Maps or OpenStreetMap (owner). Nothing of them is embedded: they learn nothing before somebody clicks.

## An activity that is suspended

- Who has paid, or pays a moment later, hears of it at once, and again when the suspension ends (owner). The booking is not changed: support decides
  whether the date is cancelled, with everything back.
- booking-service sends `booking.in-doubt.v1` and `booking.back-on.v1`, once for each booking and each suspension.

## Providers

- **Name.** Staff checked the documents under one name. A new one is proposed, and travelers see it once a moderator accepts it. The decision names
  the name that was read, so a second proposal is never accepted by mistake.
- **Bank details** (owner). Only the RIB or the Tunisian IBAN, with its check digits. payment-service encrypts holder and number with AES-256-GCM, bound to
  the provider, with a key that is not in the database. The provider sees the last digits; only `FINANCE` opens the rest, and each opening is in the
  audit log. A change needs a login of the last five minutes, and an email tells the provider. A transfer that is written down names the version of the
  account that was opened: if it changed since, finance is told.
- **Statement.** Every line of up to 24 months as CSV. A text that a spreadsheet could take for a formula is made harmless.
- **Closing** (owner). Possible when no booking is open and the account is at zero. A zero only counts once payment-service has written down as many bookings as
  booking-service knows brought money: an event that is late or failed keeps the account open. Finance or an administrator then has something to repair first. The activities leave the site. The same archive of one year as for
  travelers, then the personal and the bank details are erased.
- **Forgotten drafts** (owner). The documents of an application that was never sent: a reminder after 60 days without a change, deleted after 90.
  An application that staff sent back for corrections is not a forgotten draft and keeps them.

## The team

- **Waiting work.** Each service counts every morning what waits. notification-service sends one email for each role, with numbers and links, never a
  name (owner). Nothing is sent when nothing waits.
- **Refused reviews** can be published later, with a reason. The first decision stays in the log.
- **One log.** The browser asks the six services and puts the answers in one order. No service reads the log of another, and one that is down is named on
  the page instead of hiding the rest.
- **Photos of a destination.** Administrators add them with their description in three languages, the author and the licence, which the credits page shows.
  They take the place of the photos that come with the site. The same checks as for the photos of activities; a removed one stays in the archive.

## When Keycloak restarts

Each service checks a login with the public keys of Keycloak. It kept them five minutes, and refused people who were signed in when that time ended while
Keycloak was away: a restart was enough.

- The keys are now fetched again about twice a minute, in the background. A key that was withdrawn is refused after one minute at most, no longer after five.
- While Keycloak does not answer, the last known keys stay in use, at most ten minutes after Keycloak gave them (owner). That is enough: a login
  is valid for five minutes and cannot be renewed without Keycloak. A key that is withdrawn while Keycloak is away can be trusted that long.
- Nothing else is less strict: a login that has ended, was made for another application or has a wrong signature is refused as before.

## Stays as it is (owner)

No page for the commission. Reviews of an activity that is no longer online stay on the page of its provider. No video. The drawn chart of a new
destination needs a developer.

## Consequences

- Whoever loses `PAYOUT_ACCOUNT_KEY` loses the bank details, and the providers must give them again. The key cannot be changed while keeping them. Keep a
  copy of it apart from the backups of the database.
- The numbers of the morning are those of the morning: what arrives later is in the next email. Problems are still told at once.

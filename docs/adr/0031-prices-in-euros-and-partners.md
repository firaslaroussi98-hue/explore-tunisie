# ADR-0031: Prices in euros, and partners

**Status:** Accepted, 2026-12-29. The owner approved the plan of milestone 12b-2 with its decisions, marked "owner" here.

## About how many euros

- Travelers see "about €30" beside a price. Everything is paid, given back and counted in dinars (owner).
- Finance enters what a euro costs. payment-service keeps every rate and never changes one. No outside service is asked.
- A rate that is more than 10% away from the last one needs a second look (owner). A rate outside 1 to 9.999 dinars is refused.
- After 14 days without a new rate the euros disappear, and finance is reminded each morning from the tenth day (owner). Entering the same rate again counts.
- Euros are rounded to whole ones and are never on a button that pays. After the payment the booking shows dinars only: a later rate would give another number.
- The public site asks for the rate once a minute and waits half a second at most. Without an answer it keeps the last rate while that is valid. "No rate" is asked again after five seconds: each process of the site remembers its own answer, and one visitor meets several of them.

## Partners: the account of a hotel

- A hotel asks with its name, registration number and contact. The team accepts, refuses or later suspends it, with a reason the hotel reads.
- It sends no documents: the team can look up the number and call the hotel. We keep no copy of an identity card that we do not need.
- One account is a provider or a partner, never both (owner). Both requests hold the same lock on the profile. A draft or a refused request binds nobody.
- The partner account lives in identity-service, in a table of its own. It has one status instead of a separate application: the history keeps the earlier ones.
- An accepted hotel gets a code of eight letters and digits for its link. It is not a secret and opens nothing. It never changes, because it is printed.
- The login server gives the role `PARTNER` and the number of the partner, like for providers ([ADR-0015](0015-provider-access-in-keycloak.md)).
- The reason of a refusal or a suspension stays with the partner and is erased with the account. The audit log has the decision without it.
- A hotel can close its account once its bookings are over and it is paid. A suspended one must talk to the team first. An account that is owed money again, because a transfer came back, is not erased until finance has settled it; the same for providers.
- `PARTNERS_ENABLED` is off unless somebody sets it, so partners stay closed in production until the lawyer has answered questions 19 and 20 (owner).

## Partners: the link of a hotel

- `/h/{code}` leads to the home page with the code in the address. The site servers still never read a cookie, so a rendered page is the same for everybody; the hotel is known in the browser only.
- The hotel's browser draws the QR code itself (`qrcode-generator`, no dependencies). No outside service learns the link.
- We ask before we remember. After a yes, the cookie `__Host-hotel` holds the code, and nothing else, for seven days. After a no, or without an answer, the code counts for this visit and only travels in the address. The last link opened counts (owner).
- The booking page names the hotel, says that it receives a part of our commission and that the price is the same. The traveler can stop it there. The code is sent only when that text was shown.
- booking-service decides whether the hotel counts, from its own copy of the partners: only an active one, and never for its own booking (owner). A code that does not count is dropped without an error, because the traveler did not choose it.
- The hotel stays with the booking. If it is suspended later, that booking still earns. A booking that expired and is paid late is checked again like a new one.
- Known limit: a hotel that books with the account of somebody else cannot be recognised. The team has to notice it.

## Partners: the share of a hotel

- A hotel gets 5% of the price out of our 15%, so the provider and the traveler notice nothing (owner). `PARTNER_PERCENT` changes it for new bookings; it can never be more than the commission. Less than a millime stays with the site.
- It is earned when the outing took place or the travelers did not come. A cancelled booking earns nothing, even when a part of the price is kept (owner).
- The shares have a book of their own, `partner_entry`, apart from the one of the providers: the two have other owners, other rules and other readers. The database refuses to change or remove a line.
- The hotel sees the activity, the month and its share, because that is what travelers are told. The exact date is not stored in a line, and the hotel does not get the booking number or the time at which the line was written. Finance does.
- Finance pays by hand, with the same safeguards as for providers ([ADR-0022](0022-cancellation-and-earnings.md), [ADR-0028](0028-remaining-limits.md)): never more than is owed, never twice for one click, never to bank details that changed since, never for one's own hotel.
- A share of nothing is still a line. identity-service compares the number of bookings before it closes an account.
- Shares that were earned are paid even when partners are switched off or the hotel is suspended. A suspended hotel cannot open its space, like a suspended provider; finance still can.

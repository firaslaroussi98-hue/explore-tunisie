# ADR-0031: Prices in euros, and partners

**Status:** Accepted, 2026-12-29. The owner approved the plan of milestone 12b-2 with its decisions, marked "owner" here.

## About how many euros

- Travelers see "about €30" beside a price. Everything is paid, given back and counted in dinars (owner).
- Finance enters what a euro costs. payment-service keeps every rate and never changes one. No outside service is asked.
- A rate that is more than 10% away from the last one needs a second look (owner). A rate outside 1 to 9.999 dinars is refused.
- After 14 days without a new rate the euros disappear, and finance is reminded each morning from the tenth day (owner). Entering the same rate again counts.
- Euros are rounded to whole ones and are never on a button that pays. After the payment the booking shows dinars only: a later rate would give another number.
- The public site asks for the rate once a minute and waits half a second at most. Without an answer it shows dinars only.

## Partners: the account of a hotel

- A hotel asks with its name, registration number and contact. The team accepts, refuses or later suspends it, with a reason the hotel reads.
- It sends no documents: the team can look up the number and call the hotel. We keep no copy of an identity card that we do not need.
- One account is a provider or a partner, never both (owner). Both requests hold the same lock on the profile. A draft or a refused request binds nobody.
- The partner account lives in identity-service, in a table of its own. It has one status instead of a separate application: the history keeps the earlier ones.
- An accepted hotel gets a code of eight letters and digits for its link. It is not a secret and opens nothing. It never changes, because it is printed.
- The login server gives the role `PARTNER` and the number of the partner, like for providers ([ADR-0015](0015-provider-access-in-keycloak.md)).
- The reason of a refusal or a suspension stays with the partner and is erased with the account. The audit log has the decision without it.
- A hotel can close its account once its bookings are over and it is paid. A suspended one must talk to the team first.
- `PARTNERS_ENABLED` is off unless somebody sets it, so partners stay closed in production until the lawyer has answered questions 19 and 20 (owner).

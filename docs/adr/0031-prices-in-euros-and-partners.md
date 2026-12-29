# ADR-0031: Prices in euros, and partners

**Status:** Accepted, 2026-12-29. The owner approved the plan of milestone 12b-2 with its decisions, marked "owner" here.

## About how many euros

- Travelers see "about €30" beside a price. Everything is paid, given back and counted in dinars (owner).
- Finance enters what a euro costs. payment-service keeps every rate and never changes one. No outside service is asked.
- A rate that is more than 10% away from the last one needs a second look (owner). A rate outside 1 to 9.999 dinars is refused.
- After 14 days without a new rate the euros disappear, and finance is reminded each morning from the tenth day (owner). Entering the same rate again counts.
- Euros are rounded to whole ones and are never on a button that pays. After the payment the booking shows dinars only: a later rate would give another number.
- The public site asks for the rate once a minute and waits half a second at most. Without an answer it shows dinars only.

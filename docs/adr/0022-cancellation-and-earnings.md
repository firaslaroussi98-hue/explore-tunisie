# ADR-0022: A cancellation gives back what was agreed, once, and the rest is shared with the provider

**Status:** Accepted, 2026-12-26. The owner approved the money rules, what support sees and the commission of 15 %.

## Context

A paid booking could not be cancelled. The three policies were shown but never applied. Nothing said what the site owes a
provider. The documentation of Flouci has no amount in a refund, and two of the three policies give back a part.

## Decision

**Who may cancel**

- The traveler, until the session starts. The page says the exact refund first, even when it is nothing, and sends the
  amount that was read. If a deadline has passed in between: `409 REFUND_CHANGED`, and nothing is cancelled.
- The provider cancels a whole session, until its planned end, with a reason that the travelers read. Everyone who paid gets
  everything back.
- Support staff cancel a booking that is confirmed or not yet paid, or a whole session. For a paid booking they choose between the
  rule and a full refund, with a written reason; no other amount exists. They find a booking by its number and never see
  who made it. Nobody decides about their own booking or activity.

**How much**

- A booking keeps its rule as deadlines and percentages (`72h:100 24h:50`), copied when it is made. The settings
  `etx.booking.cancellation` only count for new bookings. The exact moment of a deadline still counts.
- What does not divide is rounded in favour of the traveler. A booking without a policy, from before, gives everything back.

**How the money goes back**

- booking-service decides the amount and announces it with the cancellation (`refundAmount`). payment-service sends it. An attempt still
  has one refund at most.
- When the company cannot return a part, nothing is sent. Finance gets the exact amount and returns it another way. The
  program never returns the full amount instead.

**What the provider is owed**

- `ledger_entry` in payment-service holds one line for each fact: price, refund, commission, payout. The database refuses to
  change or delete a line; a mistake gets a line of its own.
- The commission is a part of what is kept after the refund (`COMMISSION_PERCENT`, 15). The payment keeps the percentage
  of the moment it was created. After a full refund nobody gets anything, and nothing is written.
- It counts when a booking is completed or a no-show, and at once after a cancellation that keeps something.
- Finance transfers money by hand and writes it down, never more than the balance. The provider reads the
  lines. Bank details are not stored.

## Consequences

- Finance does not see who paid, so a refund by hand starts from the reference at the payment company.
- A provider with a session that lasts until tonight can still cancel it after some travelers have come. Support can cancel
  a booking until it counts as completed. Both are on purpose: an outing can go wrong halfway.
- Bookings that were completed before this change get no line: there was no real payment company yet.
- The texts on the site repeat the numbers of the three policies. Whoever changes the settings must change the texts.
- Travelers see a cancellation on the page of the booking; an email follows in milestone 8.
- Payouts are not automatic, and there is no statement to download.

# ADR-0021: A payment has several attempts, and only the payment company says whether one succeeded

**Status:** Accepted, 2026-12-26. Replaces ADR-0008. The owner approved the automatic refunds and what finance sees.

## Context

A payment had one state and one reference: a failed try ended it, a second try made the first untraceable, and late
money was only noted. A signed message was believed as it was. Each type of event had its own topic.

## Decision

- One payment per booking, with up to ten attempts. An attempt is saved before the company hears of it. No answer
  means `UNKNOWN`, never `FAILED`. A link that is still open is used again.
- A signed message is stored and answered at once. Then we ask the company, and compare the amount, the currency and
  the reference. The return of the traveler, the clock and finance staff are also only reasons to ask.
- A job asks again after 1, 2, 4... minutes, one hour at most. Half an hour after the time limit without a clear answer,
  finance sees the attempt. After a day the program stops asking.
  When the company says its page has expired, we ask once more an hour later.
- When the company is changed or switched off, its open attempts and refunds go to finance.
- An attempt whose link we never received ends by itself: nobody could pay with it. Should the company
  name it in a message all the same, the money counts.
- Money always counts, also after an attempt or the payment had ended. booking-service then confirms the booking if
  the places are free, and otherwise asks for a refund.
- Late and double payments go back by themselves, always in full (a part is possible after a cancellation, see
  [ADR-0022](0022-cancellation-and-earnings.md)), at most once per attempt. A refund without a clear
  answer is never sent again by the program. Finance decides: send again, or mark as returned, with a note.
- Finance sees the booking number, the amount, the dates and the state, never who paid. All it does is in the
  audit log. It cannot mark a payment as paid.
- `PaymentProvider` is the only place that knows a company. The first one is a simulator, `sandbox`. It
  refuses to start with the `prod` profile, and for any site address other than this computer.
- The address to come back to is ours; the browser only chooses the language.
- All events of a payment and its refunds are on `payment.payment.v1`, in order.

## Consequences

- Without a payment company (`none`), the site says that nothing can be paid.
- The result is shown on the page of the booking; there is no separate result page.
- Flouci's documentation (read on 2026-12-26) fits: signed messages, a status to ask for, our own reference in both. It has no
  amount in a refund and no way to ask about one. The owner asks Flouci; until then finance returns a part by hand.
- The simulator forgets everything when it restarts. Its open attempts then end up with finance, as with a real failure.
- A traveler who gives up a booking while paying gets the money back, but waits for the refund.

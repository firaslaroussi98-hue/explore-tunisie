# ADR-0020: booking-service knows the activities itself, and keeps only the name and phone of the person who books

**Status:** Accepted, 2026-12-26. The owner approved the price rule and the personal data.

## Context

A session kept its own price and title, so a suspended activity could still be booked and a session could cost
more than what staff approved. A booking asked for the name of every participant. A failed payment ended the
booking. Each type of booking event had its own topic, so their order was not guaranteed.

## Decision

- booking-service copies activities and the state of their providers from `catalog.activity.v1` and
  `identity.provider.v1`. It asks no other service when someone books.
- A session costs what its activity costs. It may have a lower price of its own, never a higher one. When the
  approved price falls below it, the approved price counts. The approved largest group limits open sessions in the
  same way.
- The traveler sends the total and the cancellation policy they saw. Another price answers `409 PRICE_CHANGED` with
  the new total, another policy `409 POLICY_CHANGED`. The
  booking keeps title, price, policy and time as they were.
- Only the person who books gives a name and a phone, with the number of adults and children. The provider sees
  both only once the booking is confirmed. They are never in an event or a log.
- Children pay the same price. The minimum group size is information for travelers, not a rule; the maximum is
  the most places a session can have.
- Booking closes 12 hours before the start. Unpaid places are held for 15 minutes, for at most three bookings
  of a person at a time.
- A failed payment changes nothing: the places stay until the 15 minutes are over. Money that comes later takes
  the places again if they are free, and is otherwise given back.
- 24 hours after the end of a session, a confirmed booking counts as completed unless the provider said no-show.
- All events of a booking are on `booking.booking.v1`, in order, each with the whole state.
- Whoever changes a booking locks the session first and then the booking, always in this order.

## Consequences

- The limit of three slows somebody who wants to block places, but does not stop them: one booking may take all
  places of a session, and can be repeated after it ends. Hardening (milestone 11) must look at this again.
- A session keeps the length it was opened with, also when a new version of the activity lasts longer.
- An activity suspended a few seconds ago can still be booked until the event arrives.
- Names of other participants from before were deleted with their table (`V4`); the first name and the counts
  were kept.
- Paid bookings and their sessions can be cancelled since [ADR-0022](0022-cancellation-and-earnings.md).
- Bookings of an activity that is suspended later stay valid. Support staff can cancel them, one session at a time.

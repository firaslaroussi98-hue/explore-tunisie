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
  approved price falls below it, the approved price counts.
- The traveler sends the total they saw. Another price answers `409 PRICE_CHANGED` with the new total. The
  booking keeps title, price, policy and time as they were.
- Only the person who books gives a name and a phone, with the number of adults and children. The provider sees
  both only once the booking is confirmed. They are never in an event or a log.
- Children pay the same price. The minimum group size is information for travelers, not a rule; the maximum is
  the most places a session can have.
- Booking closes 12 hours before the start. Unpaid places are held for 15 minutes, for at most three bookings
  of a person at a time, so that nobody blocks a session for free.
- A failed payment changes nothing: the places stay until the 15 minutes are over. Money that comes later takes
  the places again if they are free, and is otherwise given back.
- 24 hours after the end of a session, a confirmed booking counts as completed unless the provider said no-show.
- All events of a booking are on `booking.booking.v1`, in order, each with the whole state.
- Whoever changes a booking locks the session first and then the booking, always in this order.

## Consequences

- An activity suspended a few seconds ago can still be booked until the event arrives.
- Names of other participants from before were deleted with their table (`V4`); the first name and the counts
  were kept.
- A session with paid bookings cannot be cancelled, nor a paid booking, until refunds exist (milestone 7).
- Bookings of an activity that is suspended later stay valid. Staff handle them by hand for now.

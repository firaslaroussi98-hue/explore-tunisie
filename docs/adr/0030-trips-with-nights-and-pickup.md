# ADR-0030: Trips with nights, the last moment to book, and pickup

**Status:** Accepted, 2026-12-29. The owner approved the plan of milestone 12b with its decisions, marked "owner" here. Prices in euros and partners are the second part (12b-2).

## A licence before the first night

- A provider may sell a trip with nights only after the team has checked a licence (owner). Which document it must be is a question for the lawyer.
- It is a second application of the same provider, with the steps that already exist: draft, private document, decision of the staff, audit log. Nothing about the
  business is asked again. The provider can write the trip before, but not send it.
- Staff can take the permission back, with a reason. The trips leave the site at once and nobody can book them. Bookings that exist stay: support finds them in the
  list of suspended dates, with the reason `LICENCE`, and decides about them. Since milestone 13a (owner) whoever paid for such a trip is told at once, on the site and by email, and again when the licence is back. Nothing is cancelled or refunded by itself.
- The licence is checked by catalog-service when a trip is sent and when it is approved, and by booking-service when somebody books. Both know it from the events of identity-service.
- When a provider closes the account, a request that waits goes back to a draft, so nobody checks it. After a restore it can be sent again.
- **Known limit:** the site does not know until when a licence is valid. The team has to look again until the lawyer has said which document counts.

## The trip

- A trip has 1 to 29 nights, a programme and the meals for each day, and the place where people sleep. The provider writes the texts in one language. A translation is complete
  or absent, like every other text. Staff approve all of it at once ([ADR-0016](0016-activity-versions.md)).
- Something that lasts 24 hours or more has nights, and the number of nights must fit the duration. Otherwise the licence could be avoided by leaving the nights out.
  What was published before this rule and lasts 24 hours or more needs the licence too.
- When the nights of an activity change, dates that are already open and whose length no longer fits cannot be booked any more. The provider sees why and opens new ones.
  Bookings that exist keep their dates.
- Travelers can search for activities with or without nights.
- There is one more cancellation rule: everything back until 30 days before, half until 14 days before, then nothing (owner). It exists only for trips with nights. A provider may
  still choose a softer one. The numbers are in the configuration of booking-service, like the other rules.

## The last moment to book

Booking closes 12 hours before the start. A provider can ask for more, up to 14 days (owner). The limit is written into a date when it is opened, so a later change of the
activity never closes a date that travelers already see.

## Pickup

- It is included in the price (owner). The provider lists up to 20 places, and how long before the start each one is. The traveler chooses one and gives a hotel or an address.
- The place and the time must still be the ones of the activity, otherwise the answer is `409 PICKUP_CHANGED`. They are copied into the booking: a later change of the activity
  does not move somebody who has booked.
- The traveler can choose, change or remove it until booking closes, also while the activity is suspended. The booking itself therefore says which places are
  offered (`pickupPlaces`).
- The address is a personal detail. The provider sees it only once the booking is paid. It is in no event, log or email, support does not see it, the history of changes names it
  without its value, and it is erased with the name and the phone.

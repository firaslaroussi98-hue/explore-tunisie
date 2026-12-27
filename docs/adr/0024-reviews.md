# ADR-0024: Only somebody who came can review, once, without a name, and staff read it first

**Status:** Accepted, 2026-12-26. The owner approved the plan of milestone 9 and the points marked "owner".

## Context

A review could be written through the API, but no page did it and nobody was invited to. There was no time limit, no answer from the
provider and no rating in the search. Reports were stored and never shown to anybody. The events contained the comment and the
traveler's ID, and each type had its own topic.

## Decision

**Who can review**

- The traveler of a completed booking, once, until 30 days after the end of the session (`etx.review.open-for`). A booking marked as
  no-show gives no review (owner). A provider cannot review their own activity.
- review-service decides alone, from its copy of completed bookings. A booking of somebody else is `404`.
- The words cannot be changed. The traveler can delete a review: its text, its rating and the answer are erased. The row
  stays, so the booking cannot be reviewed again (owner).

**What is shown**

- A review is public once a moderator approved it (owner). So is the answer of the provider (owner).
- Readers see "Verified traveler" and the month of the outing, never a name (owner). The provider and the staff do not see more: neither
  the author nor who reported it.
- An activity without reviews shows no rating, rather than zero.

**Answers and reports**

- A provider answers a review once. An answer that staff refused cannot be replaced: the page says so before it is sent. This is the
  strict reading of "once"; allowing a second try later breaks nothing.
- Anybody who is signed in can report a published review or answer. It stays online until staff decide (owner). One
  decision is for all reports about the same text that the moderator was shown: the request names them. A report that arrives after
  the page was loaded keeps waiting.
- Somebody who reports the same text again replaces their first reason, and it waits for a decision again.
- Staff decide once about a new review or answer. A second decision from an old page is refused, so it cannot overturn a colleague.
  What is published is removed only through a report, and what was refused stays refused.
- A report about something that is no longer online needs no decision, so it is not in the list.
- Nobody decides about their own review or activity. Every decision is in the audit log.

**Events**

- `review.review.v1` is the only topic, in order. It has the rating and the state, never the words or the traveler.
- catalog-service keeps a copy of the ratings for the search and the activity page. Averages are counted from it, never added up from
  events, so a repeated event changes nothing.
- The answer of a provider changes nothing that another service needs, so it is not announced.

**Messages**

- After the outing the traveler gets one email and one message on the site, and no reminder of it (owner).
- A provider is told of a published review on the site only: it is not urgent. The author sees the decision next to the booking.

## Consequences

- Bookings completed before this change have no known end, so they cannot be reviewed.
- Reviews from before this change keep working on the activity page, but have no provider and were not announced: they do not count in the
  search or on the provider page.
- The average in the search can be some seconds behind the list of reviews.

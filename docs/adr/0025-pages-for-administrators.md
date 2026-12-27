# ADR-0025: Failed events wait in the service that could not handle them, and administrators run the site without the database

**Status:** Accepted, 2026-12-27. The owner approved the plan of milestone 10 and the points marked "owner".

## Context

The audit logs could only be read in the database. A failed event went to a `.DLT` topic that nobody could see. Handling it again would have
meant publishing it again, to every service that listens. A new category or a renamed place needed a migration, and only somebody with access
to Keycloak could block an account.

## Decision

**Audit log**

- Each service serves its own log at `/api/v1/admin/audit-log/<service>`, to `ADMIN` only. The page shows one part of the site at a time.
  Nothing collects the logs in one place. The database still refuses to change or delete a row.

**Failed events**

- After the last attempt the service saves the event in its own table `failed_event` and logs an error. This replaces the dead-letter
  topic that the brief names: a table can be listed, handled again once and closed, and needs no second store.
- "Handle again" gives the event to the listeners of that service only, in one transaction with the audit entry. Others never see it twice.
- "Give up" closes the event for good, with a reason. Rows are kept.
- When the row cannot be saved, the event is not skipped: Kafka delivers it again.
- An email that failed can be sent again as long as it is still useful: an announcement of an outing only before the outing. It gets its 48 hours again.

**Categories and destinations**

- `ADMIN` adds, changes, orders and hides them. All three languages are required. Nothing is deleted, and the address of a page never changes (owner).
- Hiding one takes it out of the choices and closes the page of a destination. Its activities stay published
  and may keep it when their provider changes something else. No other activity can take it, and staff see that it is hidden.
- A new name goes into the search text of the published activities in the same transaction.
- A new destination can be shown without photos. Its page is then plainer: photos and the chart are files in `frontend/shared/places` (owner).

**Accounts**

- `ADMIN` finds one account by its whole address or its number. There is no list and no search by name. The address travels in the body of the
  request, so it is in no log and no address of a page.
- `ADMIN` can block travelers and providers, never staff or themselves. Roles of the staff are given in Keycloak only (owner).
- The decision and its audit entry are saved first; a job then changes Keycloak and ends the sessions there, and tries again while Keycloak is down.
  Somebody who joined the staff before the job ran is not blocked. A login that is open ends within five minutes, the life of a token.
- Blocking cancels no booking and does not suspend a provider: those are separate decisions with their own rules (owner).

**No page for the settings**

- The commission and the cancellation rules stay in the configuration (owner). The brief asks for a page for "platform configuration": this is a
  deliberate gap. A change of money rules goes through a review and a deployment.

## Consequences

- Events that are already in a `.DLT` topic stay there and are not shown.
- `failed_event` keeps the payload. No event contains the name, phone or address of a person or the words of a review, but some contain account numbers.
- When a name changes in the same moment as an activity that uses it is approved for the first time, the search can keep the old name until
  the next approval of that activity.
- An administrator reads the log of six services one by one.
- A category or destination that is hidden stays on the activities that use it.

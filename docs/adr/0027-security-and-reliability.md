# ADR-0027: Several layers of protection, and the team hears of a problem before the travelers do

**Status:** Accepted, 2026-12-27. The owner approved the plan of milestone 11 and asked for the highest level of security, performance tests and
stress tests. Points marked "owner" were chosen by the owner. Nobody can promise that there are no vulnerabilities: the aim is no *known*
one, and that one mistake is never enough.

## Unpaid bookings

After three unpaid bookings within 24 hours, an account cannot book until 24 hours after the first of them (owner). Counted are holds that
expired, and those that the traveler cancelled after more than five minutes. A booking that was paid after all does not count, even if the money had to go back. The page says until when.

## Limits for each visitor

- Counted by account after the login, before it by address: a whole IPv6 `/64` counts as one. Valkey only holds a keyed hash, never the address.
- The limits differ by what a request costs: files, pages, reading, writing, and what holds places, starts a payment, stores a file or
  gives work to the team (30 at once, then one every two seconds). Many phones share one address in Tunisia, so reading is generous.
- The server of the public site asks for many visitors. The gateway gives it a signed number of the visitor, which it sends back with each call.
- Limits read the address as the routes do, decoded. The header `Forwarded` is ignored: only the proxy's `X-Forwarded-*` count.
- When Keycloak fails for a moment, a login that must be renewed gets 503 and stays. Only its clear refusal ends the session.
- When Valkey is down, nobody is signed in and nothing is counted. The public pages keep working.

## Browser rules

- Both sites send a strict `Content-Security-Policy`. A script runs only when it is one of our files, or carries the random number of that one page.
- `style-src-attr 'unsafe-inline'` remains on the public site: the sea chart places its points with style attributes. It allows no style sheet and no script.
- Cookies have the prefix `__Host-` and are `Secure`, also in development. Safari refuses them on `http://localhost`: use another browser there.

## Files

- Every document and photo is checked by ClamAV on the copy that nobody can change any more, before it can be opened (owner). When the scanner is
  down, the file is refused with a clear message and can be sent again.
- A scanner knows known viruses. The type is still checked, photos are drawn again, and documents are only opened as a download.

## Many visitors at once

A storm test filled the memory of catalog-service, which then stayed silent. Now each part has a ceiling, and says "busy, come back in five seconds" (503)
beyond it, instead of letting everybody wait:

- a service works on 100 requests at a time, and waits at most 5 seconds for a database connection;
- the gateway keeps at most 200 connections to each service;
- the public site prepares at most 30 pages at a time in each of its processes (up to four, one for each processor).

A Java program without memory ends, and Docker starts it again. The server of the public site keeps public answers for five seconds, so a change can appear
that much later; never the free places, and never anything of a person.

## Settings

With the profile `prod` no program starts with a development password, an empty secret, a public address without HTTPS, the scanner
switched off, or the description of the API switched on. It names all of them at once and never shows a value.

## Telling the team

- Finance is told of refunds and payments that need a decision, the administrators of failed events, failed emails and a disk that fills up
  (owner). The first time at once, then together at most once an hour; for the disk once a day.
- The email says what and how many, never who. It leads to the page, behind the login with two factors.
- identity-service gives notification-service the numbers of the accounts with a staff role. Its Keycloak account may therefore also read the settings
  of the realm (`view-realm`), not change them.
- If nobody has the role, the administrators are told.
- When notification-service or the mail server is down, it cannot tell anybody. Grafana has alarms of its own for that. An alarm from outside,
  for a server that is off, comes with milestone 12.

## Growth of the history

- Nothing is removed (owner). One change takes about 700 bytes: a million changes are 0.7 GB.
- Measured with two million versions: any search by record, person or date takes less than 50 ms, counting all of them 0.6 s.
- The team is told when less than 15 % of the disk is free. The dashboard shows the size of each database and of its history.

## Consequences

- The scanner needs about 1 GB of memory, and twice that for a moment when it loads new signatures.
- People behind one very busy address could meet a limit before they sign in. The dashboard shows how many are refused.

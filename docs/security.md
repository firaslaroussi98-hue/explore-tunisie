# Security

## Login

The gateway is the only OAuth 2.0 client (authorization code with PKCE). Tokens stay in its session in
Valkey. The browser holds `__Host-ETX_SESSION` (`Secure`, `HttpOnly`, `SameSite=Lax`) and a readable CSRF
token that it sends back in `X-XSRF-TOKEN` on every write. See [ADR-0010](adr/0010-gateway-sessions.md).

- `GET /login?returnTo=/path` starts the login. Only paths of this site are accepted.
- `GET /api/v1/session` returns whether somebody is signed in, the name and the roles. Never a token.
- `POST /logout` removes the session with its tokens, then ends the one in Keycloak.
- When Keycloak ends a login (too old, or stopped by an administrator), the next API call answers 401 and
  the session here ends too.
- A failed login stops at an error page.
- An `Authorization` header sent by a caller is dropped. The site servers never receive the cookie.
- Besides the session and form protection cookies, a visitor can get `__Host-hotel`, only after a yes: the public code of a hotel, for seven days. Scripts can read it,
  and it opens nothing. See [ADR-0031](adr/0031-prices-in-euros-and-partners.md).

## Who may do what

Each service validates the token (signature, issuer, audience) and checks access again. The gateway's
checks are only a first filter. While Keycloak does not answer, a service uses its last known public keys, at most ten minutes after
it got them ([ADR-0028](adr/0028-remaining-limits.md)).

- **Role:** every endpoint is denied unless the service lists it in `EndpointRules`. A test fails when a
  controller method has no rule ([ADR-0011](adr/0011-no-security-switch.md)).
- **Ownership:** checked in the application layer. Someone else's object answers 404, like a missing one.
- **Roles:** `TRAVELER`, `PROVIDER`, and the staff roles. `MODERATOR` decides on providers, activities and
  reviews, `FINANCE` on refunds and payouts, `SUPPORT` on cancellations; `ADMIN` may do all of this. `SUPER_ADMIN` may
  do the same and is the only one to open the archive and the history: only the owner gives it, in Keycloak. Support and finance never see who
  booked or paid. Nobody decides about their own booking, payment, refund, activity
  or earnings.
- **Providers:** the role `PROVIDER` and the claim `provider_id` follow the staff decision automatically
  ([ADR-0015](adr/0015-provider-access-in-keycloak.md)).

## Staff

- Every staff role includes the Keycloak role `STAFF`, and the login asks its members for a second factor
  each time. They set it up at their first login. A password reset neither replaces it nor signs in.
- After giving somebody a staff role, end their sessions in Keycloak (user, Sessions, Sign out): a session
  opened before that did not ask for the second factor.
- Every decision is written to the `audit_log` table of the service, in the same transaction, with the
  person from the token. The database refuses to change or delete a row.
  Only `ADMIN` can read the logs.
- The database also keeps every earlier version of a record and who changed it, for `SUPER_ADMIN`. It names a personal detail that changed, never
  its value ([ADR-0026](adr/0026-end-dates-instead-of-deletion.md)).
- `ADMIN` can block travelers and providers, never staff or themselves. Open logins end within five minutes. There is no list of accounts and
  no search by name ([ADR-0025](adr/0025-pages-for-administrators.md)).

`/internal/**` and `/actuator/**` are never reachable through the gateway, except the health check.

## Payment notifications

Messages of the payment company have no login: the signature is checked on the raw bytes before anything is stored. Even
then a message is only a reason to ask the company, whose answer must have the same amount, currency and reference. A
repeated message has no second effect, and the return of the browser proves nothing. Card details never reach
us. The simulator refuses to start with the `prod` profile and for any site address other than this computer.
Finance staff do not see who paid. What they do is in the audit log.

## Browser rules and limits

Both sites send a strict `Content-Security-Policy`, cannot be shown in a frame of another site, and send no address of a page to other
sites. Each visitor has a limit, stricter for what costs something; a body over 256 KB is refused before it reaches a service. After three unpaid bookings
in a day an account has to wait. See [ADR-0027](adr/0027-security-and-reliability.md).

Five wrong passwords pause a login for a minute, then longer, 15 minutes at most: a pause that never ended would let anybody shut out somebody else. Passwords
have 12 characters or more. Keycloak keeps the logins and the changes of administrators for 90 days.

## Private documents

Uploads and downloads use short-lived signed links to a private storage. The size and the type are signed,
the content is checked on a copy the applicant cannot change, and every opening by staff is in the audit
log. ClamAV checks each file before anybody can open it; when it does not answer, the file is refused. See [ADR-0014](adr/0014-private-documents.md).

## Where a visitor is

Only after a click on "Near me". Rounded to about one kilometre on the device, sent in a header and never in an address, stored nowhere. The map comes from our own
server. See [ADR-0029](adr/0029-all-of-tunisia.md).

## Photos

The same upload rules, in a separate bucket. Visitors get signed, resized copies without the place, the camera
or the name of the photographer; the original stays private. See [ADR-0017](adr/0017-activity-photos.md).

## Data

- Reviews show no name: only the month of the outing. Neither the provider nor the staff see who wrote or reported one, and its author never sees
  the notes of the staff. A review that its author takes back leaves the site at once, and its words are erased after a year.
- A traveler or a provider can close the account, after signing in again. The login stops at once. The personal details stay in the archive for a year, then a
  job erases them, unless a provider or a hotel is still owed money: finance settles it first. Bookings, payments and logs stay with only the number of the account. Backups keep erased data until they expire.
- The site never sees a password: Keycloak's own pages change the password and the email, and a new email counts once its link is opened.
- The email of a profile is the one Keycloak verified. It cannot be sent in a request.
- Only notification-service may ask for the address of someone or for the members of the team (`/internal/contacts`, `/internal/staff`, role `CONTACT_READER`), and the gateway
  never forwards those paths. It does not store or log the address. Emails to providers never name a traveler.
- Bank details of providers are encrypted one by one, with a key outside the database. The provider sees the last digits, only finance opens the rest, and every
  opening is in the audit log. A change needs a fresh login and is told by email. See [ADR-0028](adr/0028-remaining-limits.md).
- The documents of a refused application are deleted after 90 days, and those of one that was never sent after 90 days without a change.
- A draft is visible to its provider and to staff. Public answers and events contain approved content only.
- The address where a traveler is fetched is treated like the phone number: the provider sees it once the booking is paid, support never, and it is erased with it.
  See [ADR-0030](adr/0030-trips-with-nights-and-pickup.md).
- Tokens, personal data and payment payloads are never logged. Logs carry a correlation ID.
- Passwords in the Compose file and the realm are for development only.

## Checks for each push

Trivy looks for known vulnerabilities in the libraries and in our images, and for secrets in the code; `npm audit` checks the sites; CodeQL reads our
code for dangerous patterns. Any finding that has a repair stops the pipeline. Dependabot proposes updates. The actions of the pipeline are
fixed to one exact version each.

GitHub protects `main` (ruleset "Protect main"): nobody can delete it or rewrite its history, and a commit gets in only when all five jobs of the
pipeline passed on exactly that commit. So a merge goes to its milestone branch first. Who renames a job changes the ruleset too.

## Not done yet

Passwords and encryption between the parts inside the server (PostgreSQL, Kafka, Valkey), backups, and a check by somebody from outside the project: milestone 14. See the
gaps in [the roadmap](roadmap.md).

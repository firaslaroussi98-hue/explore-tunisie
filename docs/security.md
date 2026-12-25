# Security

## Login

The gateway is the only OAuth 2.0 client (authorization code with PKCE). Tokens stay in its session in
Valkey. The browser holds `ETX_SESSION` (`Secure`, `HttpOnly`, `SameSite=Lax`) and a readable CSRF
token that it sends back in `X-XSRF-TOKEN` on every write. See [ADR-0010](adr/0010-gateway-sessions.md).

- `GET /login?returnTo=/path` starts the login. Only paths of this site are accepted.
- `GET /api/v1/session` returns whether somebody is signed in, the name and the roles. Never a token.
- `POST /logout` removes the session with its tokens, then ends the one in Keycloak.
- When Keycloak ends a login (too old, or stopped by an administrator), the next API call answers 401 and
  the session here ends too.
- A failed login stops at an error page.
- An `Authorization` header sent by a caller is dropped. The site servers never receive the cookie.

## Who may do what

Each service validates the token (signature, issuer, audience) and checks access again. The gateway's
checks are only a first filter.

- **Role:** every endpoint is denied unless the service lists it in `EndpointRules`. A test fails when a
  controller method has no rule ([ADR-0011](adr/0011-no-security-switch.md)).
- **Ownership:** checked in the application layer. Someone else's object answers 404, like a missing one.
- **Roles:** `TRAVELER`, `PROVIDER`, `ADMIN`, and `MODERATOR`, `SUPPORT`, `FINANCE`, which no service uses
  yet.

`/internal/**` and `/actuator/**` are never reachable through the gateway, except the health check.

## Payment notifications

Webhooks have no login, so the payment adapter checks a signature on the raw body before anything
changes, then the amount and the currency. A repeated notification has no second effect. A browser
redirect proves nothing. The development sandbox refuses to start in the `prod` profile.

## Data

- Public reviews contain no author ID and no moderation notes.
- The email of a profile is the one Keycloak verified. It cannot be sent in a request.
- Media marked `PRIVATE` are only listed for the provider and for staff.
- Tokens, personal data and payment payloads are never logged. Logs carry a correlation ID.
- Passwords in the Compose file and the realm are for development only.

## Not done yet

Audit log, enforced two-factor authentication for all staff, private document storage and account
deletion. See the gaps in [the roadmap](roadmap.md).

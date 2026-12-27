# ADR-0010: The gateway holds the login session

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

Both portals kept access tokens in the browser (one of them in local storage), and each application
was its own OAuth client.

## Decision

- The gateway is the only OAuth 2.0 client: authorization code with PKCE.
- Tokens stay in the gateway's session, stored in Valkey. The browser gets `__Host-ETX_SESSION`
  (`Secure`, `HttpOnly`, `SameSite=Lax`) and sends the CSRF token in `X-XSRF-TOKEN` on writes.
- The gateway drops any `Authorization` header sent by a caller and forwards only the session's token.
- All sites are served through the gateway, on one origin. There is no CORS configuration.
- Each service still validates the token and checks role and ownership itself.

## Consequences

- Losing Valkey signs everybody out, and nothing else: it is never the source of truth.
- Valkey holds tokens, so it must be private and password protected in production.
- Server-side rendering calls the API anonymously, so all its requests share one rate-limit bucket.
  This must be revisited before a public launch.

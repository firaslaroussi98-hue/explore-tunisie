# Security

## Authentication

Keycloak (OIDC) issues access tokens. Each service is a Spring Security **OAuth 2.0
resource server** that validates token signature, issuer and audience. Configuration is via
`spring.security.oauth2.resourceserver.jwt.issuer-uri`.

## Roles

| Role | Granted to | Typical access |
| --- | --- | --- |
| `TRAVELER` | End users | Own bookings, profile |
| `PROVIDER` | Activity providers | Own activities/schedules/bookings |
| `ADMIN` | Staff | Moderation, provider verification, support |
| `SERVICE` | Internal clients (client-credentials) | `/api/v1/internal/**` only |

Route rules (all services, with the gateway applying the same public/authenticated split):

- Public: activity search/detail, categories, destinations, public provider summaries, open
  schedules, API docs, health, and payment webhooks (verified by signature only).
- Payment and refund endpoints require a token and enforce customer ownership.
- The gateway validates JWTs at the edge for routing/rate limiting, but downstream services
  remain the authorization authority.
- `/api/v1/provider/**` → `PROVIDER`; `/api/v1/admin/**` → `ADMIN`;
  `/api/v1/internal/**` → `SERVICE`.

## Object-level authorization (ownership)

Roles are not enough: a provider must only reach their own data. Ownership is enforced in
the domain/application layer, not just the filter chain:

- Provider controllers derive the caller's identity via `CurrentPrincipal.providerId()`
  (from the `provider_id` claim, falling back to `sub`) and every read/write is scoped to it.
- Customer booking endpoints scope to `CurrentPrincipal.userId()`.
- "Not found" and "not yours" intentionally return the same result to avoid resource
  enumeration.

## Internal endpoints

`/api/v1/internal/**` is callable only by clients holding a **client-credentials** token with
the `SERVICE` role. The gateway does not route internal paths. Booking confirmation in the
normal flow uses Kafka (`payment.succeeded.v1`), not an internal HTTP call. These endpoints
are never exposed to browsers and are excluded from public API docs.

## Payment webhooks

Payment callbacks are public at the HTTP layer because the provider cannot present an OIDC
token. The payment adapter verifies a cryptographic signature over the **raw** body before any
state change, rejects missing/invalid signatures, checks amount and currency, and records
duplicate `(provider, eventId)` deliveries. A provider redirect is never trusted as proof of
payment. The development sandbox uses HMAC-SHA256 and must never be enabled in production.

## Local development switch

`etx.security.enabled` (default `true`). When set to `false`, the filter chain permits all
requests and `CurrentPrincipal` returns a deterministic local identity. Tests use this. It is
**for local/dev and tests only — never enable `false` in production**, and gate any use behind
environment configuration that production cannot set accidentally.

## Secrets and data protection

- Configuration comes from environment variables / a secret manager; no secrets in the repo.
- Provider verification documents and other sensitive media live in a **private** MinIO
  bucket and are only served via short-lived presigned URLs (planned); only public activity
  media lives in the public bucket.
- Tokens and PII are never logged. The correlation id (not user identity) is the log key.
- Mass-assignment is avoided by using explicit request DTOs, never binding entities directly.

## Planned hardening

Refresh-token rotation, per-user consent records, and an audit trail for all admin actions
(see [roadmap.md](roadmap.md)).

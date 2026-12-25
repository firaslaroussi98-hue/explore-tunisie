# ADR-0005: OIDC resource servers with an explicit dev fallback

- **Status:** Partly replaced: the dev fallback is gone ([ADR-0011](0011-no-security-switch.md)) and the gateway logs users in ([ADR-0010](0010-gateway-sessions.md))
- **Date:** 2026-10-19

## Context

We need real, provider-agnostic authentication without hardcoding a vendor. At the same time,
running the whole stack during early development and in fast unit/slice tests should not
require a live identity provider.

## Decision

- Use **Keycloak** as the OIDC provider; services are **OAuth 2.0 resource servers** that
  validate JWTs via Spring Security (`issuer-uri`, audience validation).
- Roles live in the token (`TRAVELER`, `PROVIDER`, `ADMIN`, `SERVICE`) and are enforced per
  route. The provider identity is the **`provider_id` JWT claim** (falling back to `sub`).
- Authorization is enforced **in each service**, not at the gateway. Ownership checks
  (a provider may touch only their own resources) are always applied in the domain layer.
- Provide a single switch, `etx.security.enabled` (default `true`). When `false` the filter
  chain permits all requests and `CurrentPrincipal` returns a deterministic local principal.
  Tests set `etx.security.enabled=false`; **this must never be enabled in production**.

## Consequences

- Standard, portable security; no custom auth code; easy third-party integration later.
- Fast local/tests without Keycloak, with one clearly-named, dangerous switch.
- Every service must independently provide correct claims-to-roles mapping; the gateway is
  explicitly *not* the security boundary.

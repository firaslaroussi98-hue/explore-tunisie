# ADR-0011: No switch that turns security off (replaces the dev fallback of ADR-0005)

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

`SECURITY_ENABLED=false` allowed every request and invented a local user. Tests ran with it, so they
never tested permissions, and one wrong variable in production would have opened everything.

## Decision

- The switch and the invented user are removed. Local development uses the real Keycloak.
- Every endpoint is denied unless a service lists it in its `EndpointRules`.
- A test in each service fails when a controller method has no rule.
- `provider_id` comes from a token claim that only an administrator can set. Without the claim, the
  caller's own user ID is used, so they still reach only their own data. Milestone 2 settles how a
  verified provider receives the claim.

## Consequences

- A new endpoint answers 403 until somebody decides who may call it.
- Running a service by hand needs Keycloak, which the infrastructure command starts.

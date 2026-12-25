# ADR-0015: identity-service gives the provider role in Keycloak

**Status:** Accepted, 2026-12-25

## Context

Approving an application must let the person work as a provider. Roles live in Keycloak, which may be
down at that moment.

## Decision

- identity-service has its own Keycloak account, `etx-identity`. Its token carries one right,
  `manage-users`. Our code only ever gives or takes the role `PROVIDER` and sets `provider_id`.
- The decision is saved first and marked `access_pending`. A job applies it within seconds and repeats
  until Keycloak accepts. If the decision changes during the call, the job runs again for that provider.
- A suspension removes the role and ends the person's sessions.
- A token without `provider_id` is refused. The user ID is no longer used instead.

## Consequences

- `manage-users` can technically change any user, so its secret (`KEYCLOAK_IDENTITY_SECRET`) must be
  protected like an administrator password.
- After an approval the person signs in again to see the provider pages.
- After a suspension, a token already issued to a service call stays valid for at most five minutes.
- A realm imported before this change does not have the account: recreate the development volumes.

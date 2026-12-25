# ADR-0003: Pragmatic persistence model and migrations

- **Status:** Accepted, except money: see [ADR-0013](0013-money-in-millimes.md)
- **Date:** 2026-10-19

## Context

"Database per service" is the goal, but the pragmatic version of that principle matters:
what actually prevents accidental coupling is **schema ownership**, not necessarily separate
database servers. We also need strict, reviewable schema evolution.

## Decision

- Each service owns its schema; only that service may write to it. In local/dev the databases
  live on one PostgreSQL server but with per-service databases and roles
  (`catalog_db`, `booking_db`, ...) created by `infra/docker-compose/init/postgres`.
- Enforce this pragmatically with separate databases now, and separate servers/clusters later
  without application changes.
- **Schema is defined by Flyway migrations**; Hibernate runs with `ddl-auto=validate` and
  never mutates the schema.
- Use `UUID` ids, `TIMESTAMPTZ` in UTC, `NUMERIC(12,2)` + ISO-4217 currency code for money.
- Add DB-level `CHECK` constraints for invariants that must never be violated
  (e.g. `0 <= reserved <= capacity`, `end_at > start_at`) and partial indexes where useful
  (e.g. open payment holds).
- Give each team/service a distinct DB user; the shared server is an operational detail.

## Consequences

- Schema changes are versioned, ordered and reviewable; no production `ddl-auto` surprises.
- Cross-service queries are impossible by construction, forcing explicit APIs/events.
- The single shared server is acceptable for dev; production can split servers per service.

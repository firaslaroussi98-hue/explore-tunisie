# ADR-0013: Money as integer minor units (replaces the money rule of ADR-0003)

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

Amounts were `NUMERIC(12,2)`, which cannot hold a Tunisian price: TND has three decimals.

## Decision

- Every amount is a `BIGINT` in minor units plus an ISO 4217 code. 1 TND = 1000 millimes.
- The first migrations were rewritten, with the owner's approval, because nothing was deployed.
  From now on a merged migration is never edited.
- JSON amounts are integers. A decimal in a request is refused.

## Consequences

- Any local database created before this change must be recreated.
- Only the display layer divides, using the number of decimals of the currency.

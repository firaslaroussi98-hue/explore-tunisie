# ADR-0006: Oversell-proof capacity control

- **Status:** Accepted
- **Date:** 2026-10-19

## Context

The marketplace promise is that capacity is never oversold. Two travelers booking the last
seats at the same instant must not both succeed. Candidate mechanisms:

1. **Optimistic locking** (`@Version`) — retries on conflict, but a burst of concurrent
   bookings causes spurious failures and unfair retry storms.
2. **Pessimistic DB row locks** (`SELECT ... FOR UPDATE`) — correct but holds locks across
   the transaction and can degrade under contention.
3. **Atomic conditional SQL update** — a single statement that only mutates when the
   condition holds; the DB atomically accepts exactly one winner.
4. **Redis/counter-based locking** — fast but adds a second source of truth for a
   financial-grade invariant, which we rejected.

## Decision

- Own capacity on the `activity_schedule` row and mutate it **only** through atomic,
  conditional SQL:

  ```sql
  UPDATE activity_schedule
     SET reserved = reserved + :n
   WHERE id = :id
     AND status = 'OPEN'
     AND reserved + :n <= capacity
  ```

  A result of `0` rows updated means "not enough capacity" → the booking fails cleanly.
- Release capacity through an equally conditional, and therefore idempotent, update.
- Back this with DB constraints (`0 <= reserved <= capacity`) so a bug cannot oversell.
- Verify the invariant with a **concurrency integration test** (`BookingConcurrencyIT`) that
  fires many simultaneous bookings and asserts no oversell.

## Consequences

- The database is the single authority for capacity; the invariant holds under any
  concurrency without application-level locks or distributed coordination.
- No extra infrastructure (no Redis dependency) for correctness.
- Contention is handled by the DB; losers get a fast, clear `409 CAPACITY_UNAVAILABLE`.

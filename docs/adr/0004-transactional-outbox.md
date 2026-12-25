# ADR-0004: Transactional outbox for domain events

- **Status:** Accepted
- **Date:** 2026-10-19

## Context

Publishing to Kafka directly inside a business transaction can lose events: if the process
crashes after the DB commit but before the Kafka send, the fact is never published. This is
unacceptable for booking/payment flows.

## Decision

- Use the **transactional outbox** pattern. In the same local transaction that changes
  state, insert a row into an `outbox_event` table (`shared/outbox`).
- A separate publisher (`OutboxPublisher`) polls unpublished rows and relays them to Kafka,
  then marks them published. It is idempotent and safe to run periodically.
- Consumers are **idempotent** and deduplicate on `eventId` (at-least-once delivery).

## Consequences

- No event loss on crash between commit and publish; ordering per aggregate is preserved by
  insertion order.
- Small duplication of the outbox infrastructure per service — accepted deliberately, because
  a shared persistence library would couple services and contradict ADR-0001.
- Requires an operational sweep/poll; publishing latency is bounded by the poll interval.

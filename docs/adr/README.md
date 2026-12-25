# Architecture Decision Records

Short, immutable records of decisions that are expensive to reverse. Each states the context,
the decision, and its consequences.

| ADR | Title | Status |
| --- | --- | --- |
| [0001](0001-microservices-architecture.md) | Microservices architecture and repository layout | Accepted |
| [0002](0002-dependency-versions.md) | Pinned platform versions (Java 17 baseline) | Accepted |
| [0003](0003-persistence-and-migrations.md) | Pragmatic persistence model and migrations | Accepted |
| [0004](0004-transactional-outbox.md) | Transactional outbox for domain events | Accepted |
| [0005](0005-security-and-dev-fallback.md) | OIDC resource servers with an explicit dev fallback | Accepted |
| [0006](0006-capacity-control.md) | Oversell-proof capacity control | Accepted |
| [0007](0007-hexagonal-backend-frontend-split.md) | Hexagonal services and backend/frontend split | Accepted |
| [0008](0008-payment-provider-sandbox.md) | Payment provider port and dev-only sandbox | Accepted |

## Adding an ADR

Create `NNNN-short-title.md` with sections **Status**, **Context**, **Decision**,
**Consequences**. Never edit an accepted ADR's decision; supersede it with a new one.

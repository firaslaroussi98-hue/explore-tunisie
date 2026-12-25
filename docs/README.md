# Documentation index

This documentation describes the **implemented** system first, with clearly marked plans
for what comes next. Where a document describes something not yet built, it says so.

| Document | Purpose |
| --- | --- |
| [01-product-requirements.md](01-product-requirements.md) | Product vision, roles, capabilities |
| [02-architecture.md](02-architecture.md) | System architecture, communication, infrastructure |
| [03-service-map.md](03-service-map.md) | Service responsibilities, data ownership, dependencies |
| [04-domain-model.md](04-domain-model.md) | Entities and relationships per service |
| [05-state-machines.md](05-state-machines.md) | Booking and payment state transitions |
| [06-api.md](06-api.md) | REST API conventions and implemented endpoints |
| [events/README.md](events/README.md) | Kafka event envelope and event catalog |
| [security.md](security.md) | Authentication, authorization, object-level rules |
| [testing.md](testing.md) | Test strategy and how to run each layer |
| [local-development.md](local-development.md) | Run the whole stack locally |
| [deployment.md](deployment.md) | Production deployment and operations |
| [troubleshooting.md](troubleshooting.md) | Common problems and fixes |
| [roadmap.md](roadmap.md) | Milestones: implemented vs. planned |
| [adr/](adr/) | Architecture Decision Records |

## Reading order

New contributors should read: architecture → service map → domain model → state machines,
then the ADRs relevant to the area they are changing.

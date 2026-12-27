# Documentation index

The brief says what to build. Everything else describes the code as it is.

| Document | Purpose |
| --- | --- |
| [BRIEF.md](BRIEF.md) | What to build, the rules and the milestones |
| [01-product-requirements.md](01-product-requirements.md) | Product vision, roles, capabilities |
| [02-architecture.md](02-architecture.md) | System architecture, communication, infrastructure |
| [03-service-map.md](03-service-map.md) | Service responsibilities, data ownership, dependencies |
| [04-domain-model.md](04-domain-model.md) | Entities and relationships per service |
| [05-state-machines.md](05-state-machines.md) | Booking and payment state transitions |
| [06-api.md](06-api.md) | REST API conventions and implemented endpoints |
| [events/README.md](events/README.md) | Kafka event envelope and event catalog |
| [security.md](security.md) | Authentication, authorization, object-level rules |
| [legal-questions.md](legal-questions.md) | What the lawyer has to answer before production |
| [testing.md](testing.md) | Test strategy and how to run each layer |
| [local-development.md](local-development.md) | Run the whole stack locally |
| [deployment.md](deployment.md) | Production deployment and operations |
| [troubleshooting.md](troubleshooting.md) | Common problems and fixes |
| [roadmap.md](roadmap.md) | Milestones and known gaps |
| [integration-validation.md](integration-validation.md) | Manual scenarios across services |
| [adr/](adr/) | Architecture Decision Records |

## Reading order

New contributors should read: architecture → service map → domain model → state machines,
then the ADRs relevant to the area they are changing.

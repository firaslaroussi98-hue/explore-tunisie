# Explore Tunisia

A marketplace where travelers find and book experiences from local providers, starting with
El Haouaria. The name is temporary and lives in configuration (`SITE_NAME`).

**State: milestone 1 of 12, the foundation.** You can open a destination page in French, Arabic and
English and sign in. Booking, payment and review services exist with their rules and tests, but no
traveler can book from the site yet. See [the roadmap](docs/roadmap.md).

## Start it

You need Docker, and nothing else:

```bash
cd infra/docker-compose
docker compose --profile apps up -d --build --wait
```

| Address | What |
| --- | --- |
| http://localhost:8080 | Public site |
| http://localhost:8080/provider/ | Provider portal |
| http://localhost:8080/admin/ | Admin portal |
| http://localhost:8081 | Keycloak (`admin` / `admin`) |
| http://localhost:8025 | Every email the system sends |

Demo users: `traveler1`, `provider1`, `moderator1`, `finance1` and `admin1`, password `dev-password`.
Staff set up two-factor authentication at their first login.

To work on the code, start only the infrastructure and follow
[local development](docs/local-development.md).

## How it is built

```
browser ── api-gateway ──┬── traveler-web (React, rendered on the server)
           login session │── provider-portal, admin-portal (React, static)
           CSRF, limits  └── identity, catalog, booking, payment, review, notification
                                 each with its own PostgreSQL database, linked by Kafka events
```

| Area | Choice |
| --- | --- |
| Backend | Java 25, Spring Boot 4.2, Spring Cloud Gateway, Maven |
| Data and events | PostgreSQL 18, Flyway, Kafka 4.4, transactional outbox |
| Login | Keycloak 26.8, with the session in the gateway (Valkey) |
| Frontend | React 19, React Router 8, TypeScript, Tailwind CSS 4, i18next |
| Tests | JUnit, Testcontainers, ArchUnit, Vitest, Playwright, axe |

## Read more

[Documentation index](docs/README.md) · [Brief](docs/BRIEF.md) · [Decisions](docs/adr/README.md) ·
[Commands and rules](CLAUDE.md)

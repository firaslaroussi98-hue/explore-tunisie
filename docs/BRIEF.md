> **Note, 2026-12-25.** This is the original brief, unchanged below. One decision overrides it:
> the frontend is **React**, not Angular. Read every Angular item as its React equivalent
> ([ADR-0009](adr/0009-react-frontend.md)).

# Explore Tunisia: project brief for Claude Code

You are the lead engineer on a tourism experience marketplace. I am a full-stack developer (Java, Spring Boot, Angular). **This folder already contains Spring Boot and Angular code that I created.** Build on it. Do not regenerate it, replace it or change framework.

## START HERE

Do only these steps now, then stop and wait for my approval:

1. Inspect the folder: structure, build tool, Java, Spring Boot, Angular and Node versions, dependencies, configuration, existing code, Git state. Run the existing builds and tests and report the real results.
2. Compare what exists with this brief. List what to keep, upgrade, move or add, and why. If the backend is a single application, propose how to reach the service layout below while keeping my code and package names.
3. Check the versions in section 2 on official websites. Tell me if something changed or is incompatible.
4. Challenge this brief: contradictions, race conditions, security gaps, anything too heavy for one developer.
5. Ask me the questions only I can answer, most important first, each with your recommendation.
6. Propose a detailed plan for milestone 1 only.

After I approve: save this brief as `docs/BRIEF.md`, record major decisions as short files in `docs/adr/`, and create a `CLAUDE.md` under 100 lines with the exact build, test and run commands, the rules of section 9, and a pointer to the brief. Later sessions depend on these files. Then build milestone 1.

---

## 1. Product

Travelers discover and book authentic experiences from verified local providers. Launch destination: **El Haouaria, Tunisia**. New destinations must be data, not code. "Explore Tunisia" is a temporary name, so keep it in configuration.

Possible categories: boat trips, kayaking, hiking, camping, guided tours, cultural and culinary experiences, workshops, family and group activities. Seed data must be clearly fictional. Never present an invented provider, price or review as real.

**Priorities, in order:** reliable availability and booking; trust and honest information; beautiful, fast, photo-led discovery on a phone; a provider interface for non-technical people; French, Arabic and English treated equally.

**Roles**
- *Visitor:* browse, search, view activities, providers and reviews.
- *Traveler:* profile, booking, payment, booking history, cancellation, refund status, notifications, reviews, reports, account deletion.
- *Provider* (after verification): business profile, private documents, activities, media, prices, sessions and capacity, own bookings and participants, completion and no-show, replies to reviews, statistics, amounts due.
- *Staff*, with separate permissions: `MODERATOR` (providers, activities, reviews, reports), `SUPPORT` (bookings, cancellations), `FINANCE` (refunds, payouts), `ADMIN` (users, categories, destinations, configuration, audit log).

**Traveler pages:** home, search, category, destination, activity detail, provider profile, checkout, payment result, confirmation, my bookings, booking detail, review, notifications, profile, error pages.
**Back office pages:** provider dashboard, verification, activity editor, sessions calendar, bookings, reviews, statistics; staff queues for verification, moderation, refunds and reports, plus users, categories, destinations, audit log and failed messages.

**Not in this version:** social feed, video, AI planner, personalised recommendations, wishlists, coupons, loyalty, automatic payouts, mobile apps. Do not build or prepare services for them.

## 2. Technology

Checked in December 2026. Use the latest patch of each line and let the Spring Boot BOM manage what it covers. If my project uses older versions, propose the upgrade as a separate first step.

| Area | Choice |
|---|---|
| Backend | Java 25 LTS with virtual threads, Spring Boot 4.2.x, Spring Cloud 2026.0.x (gateway only). Fallback: Boot 4.1.x with Spring Cloud 2025.1.x |
| Build | Keep the build tool already in the project |
| Database | PostgreSQL 18, Flyway, Hibernate with `ddl-auto=validate` |
| Messaging | Apache Kafka 4.3.x in KRaft mode (ZooKeeper no longer exists) |
| Identity | Keycloak 26.8.x, at least 26.8.4 because of recent security fixes |
| Sessions, rate limits | Valkey. Never the source of truth for bookings |
| Files | S3 API through AWS SDK for Java v2, with SeaweedFS in development. **Not MinIO:** its community repository was archived in April 2026 |
| Images | imgproxy with signed URLs |
| Frontend | Angular 22 with TypeScript 6.0: standalone components, signals, zoneless, `OnPush`, Signal Forms, `httpResource`, SSR with incremental hydration on public pages |
| UI | Tailwind CSS 4, Angular CDK and Angular Aria, with our own small component library. No second UI kit |
| Languages | Transloco or an equivalent runtime i18n library. Check Angular 22 and SSR support first |
| API client | Generated from OpenAPI. Never write API types by hand |
| Maps | MapLibre GL with OpenStreetMap-based tiles. Check usage terms first |
| Tests | JUnit 6, Testcontainers 2, ArchUnit, WireMock, Vitest, Playwright, axe |
| Operations | Docker Compose, OpenTelemetry with `grafana/otel-lgtm`, Mailpit, GitHub Actions, Trivy |

Do not add Kubernetes, a service mesh, Eureka, Config Server, OpenSearch or a schema registry.

**Spring Boot 4 differs from most examples online.** Check the official docs: starters were split and renamed (`-webmvc`, `-flyway`, `-kafka`, `-security-oauth2-resource-server`), Jackson 3 uses `tools.jackson`, `@MockBean` became `@MockitoBean`, and Testcontainers 2 renamed artifacts and packages. Use Spring HTTP interface clients, not OpenFeign.

## 3. Architecture

Microservices are a deliberate choice. Do not turn the project into a monolith. Create each service only when its milestone starts.

| Service | Owns |
|---|---|
| gateway | Routing, browser sessions, CSRF, rate limits, correlation ID. No business logic |
| identity | Profiles, provider businesses, verification, private documents |
| catalog | Activities, translations, prices, policies, media metadata, categories, destinations, moderation, search |
| booking | Sessions, capacity, bookings, participants, cancellations |
| payment | Payments, attempts, webhooks, refunds, provider ledger |
| notification | In-app messages, emails |
| review | Reviews, replies, reports |

- One database and one login per service. No service reads another's data. One PostgreSQL server is enough in development.
- Shared library: technical code only (errors, security, outbox, telemetry). Never domain classes.
- Package by feature. Use hexagonal structure in booking and payment; keep simple features simple.
- Frontend: one Angular workspace with two applications, `web` (public, SSR) and `backoffice` (provider and staff, lazy-loaded by role), plus shared libraries.

**REST** when the caller needs an answer now. Internal endpoints are under `/internal/**`, never routed by the gateway, and protected by client credentials. Every call has a timeout. Retry only idempotent calls.

**Kafka** for facts that already happened. One topic per aggregate, keyed by its ID, so its events stay in order: `identity.provider.v1`, `catalog.activity.v1`, `booking.booking.v1`, `booking.availability.v1`, `payment.payment.v1`, `review.review.v1`.
- Envelope: `eventId`, `eventType`, `schemaVersion`, `occurredAt`, `aggregateId`, `aggregateVersion`, `correlationId`, `payload`. No personal data.
- Publish only through a transactional outbox that preserves order.
- Consumers save the event ID in the same transaction as the effect, and ignore versions older than the one they hold.
- A few blocking retries, then a dead-letter topic with an alert and a replay action.
- Services keep local copies built from events: catalog keeps availability so search can filter by date; booking keeps published activities; review keeps completed bookings. The owning service always makes the final decision.

## 4. Booking rules

    PENDING_PAYMENT -> CONFIRMED -> COMPLETED | NO_SHOW | CANCELLED
    PENDING_PAYMENT -> EXPIRED | CANCELLED
    EXPIRED -> CONFIRMED   (only for a late payment, if places are still free)

- Capacity can never be oversold. Reserve with one atomic statement, plus a `CHECK` constraint:

      UPDATE activity_session SET reserved = reserved + :n
       WHERE id = :id AND status = 'OPEN' AND booking_closes_at > now()
         AND reserved + :n <= capacity;

- Booking, history and outbox event are saved in the same transaction. Release places in the same transaction as the status change, once only.
- Places are held for 15 minutes. A failed payment attempt does not end the booking; the traveler can retry until the hold ends.
- Creating a booking requires an `Idempotency-Key`. The same key and body returns the first result.
- The request contains the total the traveler saw. If the price changed, return 409 with the new total.
- Save a snapshot of title, price, currency, policy and session time. Later edits never change it.
- If payment arrives after expiry, try to reserve again; if sold out, or if the booking was cancelled, refund.
- A confirmed booking becomes completed when the provider marks it, or automatically 24 hours after the session ends.
- Cancellation policies (configurable): Flexible, 100% until 24 h before; Moderate, 100% until 72 h, then 50% until 24 h; Strict, 50% until 7 days. If the provider cancels, always 100%.

## 5. Payment rules

- Money is an integer in minor units plus currency. **TND has 3 decimals: 1 TND = 1000 millimes.** Never use `double`.
- Attempt states: `CREATED`, `REDIRECTED`, `SUCCEEDED`, `FAILED`, `EXPIRED`, `UNKNOWN`. Refund states: `REQUESTED`, `PROCESSING`, `COMPLETED`, `FAILED`, `MANUAL_REQUIRED`. Booking, payment and refund statuses are separate.
- Define a `PaymentProvider` interface. First build a **simulator** that can succeed, fail, delay, and send webhooks twice or never. The application must refuse to start with it in production.
- Save the attempt and commit before calling the provider. Never call an external system inside a database transaction. A timeout means `UNKNOWN`, not `FAILED`.
- Webhook: verify the signature on the raw body, store it with a unique key, answer quickly, then ask the provider for the status and compare amount, currency and reference. A browser redirect proves nothing.
- Reconcile unresolved attempts with a scheduled job, then alert staff. If two attempts succeed, refund the second.
- Card data never reaches our servers.
- Provider earnings: an append-only ledger (gross, commission, refund, payout). Payouts are manual in this version.
- First real provider: Flouci. Then possibly Konnect, whose webhook carries only a reference, so always check the status by API. Read their current official docs before coding, especially refund limits. Never invent their behaviour.

## 6. Security

- The gateway is the OAuth 2.0 client (authorization code with PKCE). Tokens stay on the server; the browser has only a `Secure`, `HttpOnly`, `SameSite=Lax` cookie, with CSRF protection. No tokens in local storage. Personal pages are never cached by SSR.
- Each service validates the token itself, then checks both role and ownership. Someone else's object returns 404.
- Every endpoint denies by default, and a test fails if one has no explicit rule.
- Staff need two-factor authentication. Staff decisions, refunds and document access go to an append-only audit log.
- Uploads: short-lived presigned PUT to a private bucket, random key, then check the real type and size before publishing. Remove photo location data. Provider documents are in a separate private bucket.
- Never log tokens, personal data, documents or payment payloads. No secrets in Git.

## 7. Experience and quality

- Mobile first (360 px). Photography leads. The design should feel like this coast, not like a template. Before building discovery, show me two different visual directions as real screens.
- Every screen has loading, empty, error and success states. WCAG 2.2 AA and full keyboard use.
- All interface text is in translation files. Arabic is truly right-to-left; use CSS logical properties. Activity content is stored per language, and a missing translation shows the original with a label.
- Store times in UTC and show them in `Africa/Tunis`.
- Search uses PostgreSQL full-text with `unaccent` and `pg_trgm`. Filters live in the URL.
- Public pages have metadata, structured data, sitemap and `hreflang`. Targets on a simulated mid-range phone: LCP under 2.5 s, CLS under 0.1.
- API: `/api/v1`, DTOs separate from entities, pagination, RFC 9457 errors with a stable `code` that the frontend translates.

## 8. Milestones

Each one delivers database, API, UI, translations and tests together. Work on one at a time.

1. **Foundation:** adapt my project to the layout; one command starts the infrastructure; login through Keycloak; one server-rendered page shows a destination from PostgreSQL through the gateway in three languages; CI is green.
2. **Providers:** profiles, application, documents, verification, permissions, audit log, first events with outbox.
3. **Activities:** editor, translations, prices, media, moderation. The approved version stays online while edits are reviewed.
4. **Discovery:** visual direction, home, search, activity detail, SEO.
5. **Booking:** sessions, capacity, holds, expiry, checkout until payment.
6. **Payment:** simulator, webhooks, confirmation, reconciliation.
7. **Cancellation:** policies, refunds, ledger.
8. **Notifications:** in-app, email, reminders.
9. **Reviews:** one per completed booking, replies, reports, ratings.
10. **Back office:** everything left in the page list, dead-letter replay, account deletion.
11. **Hardening:** security review, load tests, dashboards, alerts, failure tests.
12. **Production:** real payment provider, one Linux server with Docker Compose and Caddy, tested backups and rollback.

**Tests that must exist** (real PostgreSQL and Kafka through Testcontainers, never H2):
- 50 parallel requests for the last place: exactly one succeeds.
- A repeated booking request, webhook or Kafka event has a single effect. A forged webhook is rejected.
- Hold expiry and payment at the same moment; payment after expiry, with and without free places.
- Provider timeout, then reconciliation. Two successful attempts, then one refund.
- Kafka or email unavailable: bookings still work, and messages are sent later.
- Access to another traveler's booking or another provider's activity returns 404.
- An unfinished upload is cleaned up. A cancellation never refunds twice.
- Full browser journey in French and Arabic: search, book, pay, cancel.

## 9. Working rules

1. Never delete or overwrite my work without explaining it and getting my approval. Work on a branch and commit small steps. Do not push unless I ask.
2. For each milestone: inspect, plan, wait for my approval, build in small slices, verify.
3. Write the failing test first for booking, payment, permissions and events.
4. Done means the build and tests ran and passed. Show the command and the end of its output. If something was not run, say so.
5. Open new pages in a browser and check them at 360 px and 1280 px, in French and Arabic.
6. Before finishing a milestone, have a fresh subagent review the changes against this brief for correctness and security only, then fix the real problems.
7. Ask me about anything affecting money, security, personal data or service boundaries. For small reversible choices, decide and record it.
8. Unfinished code must fail clearly. Never fake success or invent an external API.
9. Never edit a migration that is already merged. Keep documentation true to the code.

## 10. Defaults until I decide otherwise

Commission 15%. Charge in TND only. Online payment only. Booking closes 12 hours before the start. Reviews allowed for 30 days.

Remind me before milestone 12 to confirm: the merchant contract and whether foreign cards work; whether collecting money for providers is allowed; whether a category A travel agency licence is required; INPDP declaration and hosting location; the permits required for maritime activities.

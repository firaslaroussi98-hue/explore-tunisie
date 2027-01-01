# Deployment

Nothing is deployed yet. Production is milestone 14: one Linux server with Docker Compose and Caddy,
tested backups and a tested rollback. This page lists what is already known.

## Settings that must change from development

| Setting | Service | Production value |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | all | `prod` (the payment simulator then refuses to start) |
| `*_DB_PASSWORD`, `KEYCLOAK_ADMIN_PASSWORD` | all | Secrets, not in Git |
| `GATEWAY_CLIENT_SECRET` | gateway | New secret, also set in Keycloak |
| `VALKEY_PASSWORD` | gateway | Required: Valkey holds the login tokens |
| `KEYCLOAK_PUBLIC_URL`, `KEYCLOAK_ISSUER_URI` | gateway, services; the first also web | Public HTTPS address |
| `FORWARD_HEADERS_STRATEGY` | gateway | `framework`, only behind Caddy |
| `KEYCLOAK_IDENTITY_SECRET` | identity | New secret, also set in Keycloak. It can change every user: protect it like an administrator password |
| `KEYCLOAK_ACCOUNTS_SECRET` | identity | New secret, also set in Keycloak for the client `etx-accounts`. Asks booking-service and payment-service before an account is closed |
| `BOOKING_SERVICE_URL`, `PAYMENT_SERVICE_URL` | identity | Addresses inside the server |
| `PARTNERS_ENABLED` | identity, booking | `false`. Hotels cannot join and their links do not work. Set it to `true` only once the lawyer has answered questions 19 and 20 of [legal-questions.md](legal-questions.md) |
| `ASSISTANT_ENABLED` | assistant, web | `false` unless the model runs. See "The AI assistant" |
| `ASSISTANT_SERVICE_URL` | gateway | Address inside the server, also when the assistant is off |
| `ASSISTANT_MODEL_URL`, `CATALOG_SERVICE_URL`, `KAFKA_BOOTSTRAP_SERVERS` | assistant | Addresses inside the server. It does not use Kafka, but like every service it refuses to start with the address from development |
| `ARCHIVE_KEEP_FOR` | identity, review | How long personal details stay after an account or a review has ended, `P1Y`. The same in both |
| `KEYCLOAK_NOTIFICATION_SECRET` | notification | New secret, also set in Keycloak. It can read the address of every user |
| `KEYCLOAK_TOKEN_URL`, `IDENTITY_SERVICE_URL` | notification | Addresses inside the server |
| `EMAIL_ENABLED`, `EMAIL_FROM`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_STARTTLS` | notification | `true`, an address of our own domain, and the account at the email company. `SMTP_STARTTLS=true` refuses to send in clear text |
| `KEYCLOAK_ADMIN_URL` | identity | Keycloak's address inside the server, never through the public proxy |
| `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY` | identity, catalog | New keys, each limited to its own bucket |
| `STORAGE_ENDPOINT`, `STORAGE_PUBLIC_ENDPOINT` | identity, catalog | The storage, and its HTTPS address for browsers |
| `IMAGES_KEY`, `IMAGES_SALT` | catalog, imgproxy | New random values in hexadecimal, the same in both |
| `IMAGES_URL` | catalog, gateway | Address of imgproxy inside the server. Its storage key may only read the photo bucket |
| `PUBLIC_URL` | web, payment, notification | Public address. Travelers come back to it after paying, and the links in emails start with it |
| `SITE_NAME` | web, notification | Final name |
| `CONTACT_EMAIL` | web, notification | The address that travelers and providers write to. On the Contact page and at the end of every email |
| `CONTACT_PHONE` | web | Shown on the Contact page when it is set |
| `OWNER_NAME`, `OWNER_ADDRESS`, `OWNER_REGISTRATION` | web | Who publishes the site, with the number in the business register |
| `LEGAL_TEXTS_APPROVED` | web | The day on which the lawyer approved the terms and the privacy text, like `2027-01-31`. See [legal-questions.md](legal-questions.md) |
| `PAYOUT_ACCOUNT_KEY` | payment | New random key for the bank details: `openssl rand -hex 32`. Keep a copy apart from the backups: without it nobody can read them again, and it cannot be changed later |
| `NOTIFICATION_DIGEST_AFTER` | notification | Time in Tunisia from which the team gets the email about waiting work, `07:00` |
| `PAYMENT_PROVIDER` | payment | `none` until a real payment company is connected: the site then says that nothing can be paid |
| `COMMISSION_PERCENT` | payment | Part of the site in what is kept, 15. A change counts for new bookings |
| `PARTNER_PERCENT` | payment | What a hotel gets of the price out of that commission, 5. A change counts for new bookings. More than the commission, and the service does not start |
| `SCANNER_HOST`, `SCANNER_PORT` | identity, catalog | The virus scanner inside the server. It needs 1 GB of memory, 2 GB while it loads new signatures |
| `MAX_UNPAID_PER_DAY` | booking | Unpaid bookings before an account has to wait, 3 |
| `DISK_PATH`, `DISK_WARN_BELOW_PERCENT` | notification | Which disk is watched, and when the team is told, 15 |
| `MAX_REQUESTS` | all services | Requests that one service works on at the same time, 100. More get "busy" |
| `WEB_WORKERS` | web | Processes of the public site. Without it one for each processor, four at most |
| `TRACING_SAMPLING_PROBABILITY` | all | `0.1`: following every request costs the gateway much of its time |
| `ALERT_EMAIL`, `ALERT_FROM`, `ALERT_SMTP_HOST` | Grafana | Who gets the alarms |

Update payment-service before booking-service: an older one would return the whole price where only a part was agreed
(milestone 7). Update identity-service before notification-service: it announces the providers again, and a provider who is not
known yet gets no message (milestone 8).

With the profile `prod` no program starts with a value from development, an empty secret, a public address without HTTPS or a scanner that is switched
off. It lists everything that is wrong at once.

For a realm that already exists, add by hand what is new in `infra/keycloak/realm-export.json`: with milestone 11 the role `view-realm` of `realm-management` for the
account of `etx-identity`, the numbers for wrong passwords, the longer password, and the events;
with milestone 12b the role `PARTNER`, the attribute `partner_id` of the user profile, and in the client scopes the claim `partner_id` and the role. Without them a hotel is
accepted but gets no access: identity-service tries again and logs an error.

Also needed: a production realm without the demo users, Keycloak in production mode, HTTPS, and only the
proxy's ports open.

## Images

`backend/Dockerfile` builds any service (`--build-arg MODULE=catalog-service`). `frontend/Dockerfile`
builds the public site (`--target web`) and the back office (`--target backoffice`).

The proxy must replace `X-Forwarded-For`, not add to it: the gateway counts each visitor by it. Caddy does so. The gateway ignores
the header `Forwarded`; let the proxy remove it as well (`header_up -Forwarded`).

Give every container a memory limit: a Java program takes up to three quarters of what it sees.

Put a cache in front of `/images/`: each copy is otherwise made again for every visitor.

## The AI assistant

The model is one file, `gemma-4-E2B-it-Q4_0.gguf` (Gemma 4 E2B, Apache 2.0, about 3 GB), which is not in Git. Put it into a folder and check it first:
its SHA-256 is `8e30dff3ac4c8434c49a7036fa15564bdbb6044e42bf04550bf1a096ad7e6a52`. Set `ASSISTANT_MODEL_DIR` to that folder and `ASSISTANT_ENABLED=true`
in `.env`, then start with `--profile ai` as well. It needs about 2 GB of memory and four processor cores (`ASSISTANT_THREADS`), and works on one message at a time. Without it everything else runs as always.
The container has no internet, but on Linux it may still reach what listens on all addresses of the server itself: close that with the firewall.

## Monitoring

Every service answers `/actuator/health`. Traces and metrics go to an OpenTelemetry endpoint when
`OTLP_EXPORT_ENABLED=true`. The Compose profile `observability` starts Grafana with the dashboard "Explore Tunisia" and the alarms of
`infra/observability`: a service that is silent, errors, slowness, failed messages, Kafka, the disk. In development they arrive in Mailpit. That image opens
Grafana to everybody who reaches its port: production needs a login (`GF_AUTH_ANONYMOUS_ENABLED=false`).

The history is never deleted: about 0.7 GB for a million changes.

## Database changes

Flyway runs at startup. Add new columns first, move the data, remove the old ones in a later release, so
the previous version keeps working and can be restored.

# Deployment

Nothing is deployed yet. Production is milestone 12: one Linux server with Docker Compose and Caddy,
tested backups and a tested rollback. This page lists what is already known.

## Settings that must change from development

| Setting | Service | Production value |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | all | `prod` (the payment simulator then refuses to start) |
| `*_DB_PASSWORD`, `KEYCLOAK_ADMIN_PASSWORD` | all | Secrets, not in Git |
| `GATEWAY_CLIENT_SECRET` | gateway | New secret, also set in Keycloak |
| `VALKEY_PASSWORD` | gateway | Required: Valkey holds the login tokens |
| `KEYCLOAK_PUBLIC_URL`, `KEYCLOAK_ISSUER_URI` | gateway, services | Public HTTPS address |
| `FORWARD_HEADERS_STRATEGY` | gateway | `framework`, only behind Caddy |
| `KEYCLOAK_IDENTITY_SECRET` | identity | New secret, also set in Keycloak. It can change every user: protect it like an administrator password |
| `KEYCLOAK_ACCOUNTS_SECRET` | identity | New secret, also set in Keycloak for the client `etx-accounts`. Asks booking-service and payment-service before an account is closed |
| `BOOKING_SERVICE_URL`, `PAYMENT_SERVICE_URL` | identity | Addresses inside the server |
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
| `PAYMENT_PROVIDER` | payment | `none` until a real payment company is connected: the site then says that nothing can be paid |
| `COMMISSION_PERCENT` | payment | Part of the site in what is kept, 15. A change counts for new bookings |

Update payment-service before booking-service: an older one would return the whole price where only a part was agreed
(milestone 7). Update identity-service before notification-service: it announces the providers again, and a provider who is not
known yet gets no message (milestone 8).

With the profile `prod`, identity-service, catalog-service and notification-service do not start with the development
secrets of Keycloak, the storage and imgproxy. The other services do not check theirs yet.

Also needed: a production realm without the demo users, Keycloak in production mode, HTTPS, and only the
proxy's ports open.

## Images

`backend/Dockerfile` builds any service (`--build-arg MODULE=catalog-service`). `frontend/Dockerfile`
builds the public site (`--target web`) and the back office (`--target backoffice`).

Put a cache in front of `/images/`: each copy is otherwise made again for every visitor.

## Monitoring

Every service answers `/actuator/health`. Traces and metrics go to an OpenTelemetry endpoint when
`OTLP_EXPORT_ENABLED=true`; the Compose profile `observability` starts Grafana for development.

## Database changes

Flyway runs at startup. Add new columns first, move the data, remove the old ones in a later release, so
the previous version keeps working and can be restored.

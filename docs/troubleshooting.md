# Troubleshooting

**`invalid target release: 25`**: Maven uses an older JDK. Point `JAVA_HOME` at a JDK 25.

**`Could not find a valid Docker environment` during `mvn verify`**: start Docker, or use existing
servers ([testing](testing.md)).

**The Backend job on GitHub fails after about 30 seconds, before any test**: Maven Central limited the
downloads. This can happen on the first build of a branch, `main` included, after a library changed: caches
are not shared between branches. `backend/.mvn/maven.config` makes Maven retry for longer. Run the job again.

**Docker Desktop does not start on Windows**: enable the Virtual Machine Platform. In an administrator
terminal run `wsl.exe --install --no-distribution`, then restart the computer.

**`Flyway checksum mismatch` on a local database**: the first migrations were rewritten in December 2026
([ADR-0013](adr/0013-money-in-millimes.md)). Recreate the local volumes with `docker compose down -v`.
This deletes the local data. Never edit a merged migration.

**`Schema-validation: missing column`**: Hibernate never changes the schema. Add a migration.

**Every request to the gateway is slow or fails**: Valkey is not reachable. Sessions live there.

**403 on a new endpoint**: it has no entry in the service's `EndpointRules`. This is intended.

**403 on a write from the browser**: the `X-XSRF-TOKEN` header is missing. Use the client in
`frontend/shared/api`.

**503 `SERVICE_UNAVAILABLE` from the gateway**: the service or site behind that address is not running.

**Login shows "invalid redirect"**: open the site at http://localhost:8080. Keycloak accepts only that
address.

**Upload answers 503 `SCANNER_UNAVAILABLE`**: ClamAV is not running, or still loading its signatures: `docker compose ps scanner`.

**A program stops with "Production refuses these settings"**: the profile `prod` is on. The message names each setting to change
([deployment](deployment.md)).

**429 `TOO_MANY_REQUESTS`**: the limit for one visitor. In production every visitor counts as one if `FORWARD_HEADERS_STRATEGY` is missing.

**A script or style is missing and the browser console names the Content Security Policy**: only files of our own may be loaded. Do not add inline scripts.

**The realm did not change**: Keycloak imports it only at the first start. Recreate its database. Or add by hand
what is new in `infra/keycloak/realm-export.json`: with milestone 10b the roles `SUPER_ADMIN` and `ACCOUNT_CHECKER`, the client `etx-accounts`, and the
required action "Update Email". Without them nobody can close an account or change an email.

**A Kafka event does not arrive**: look for rows with an empty `published_at` in `outbox_event`, then at
"Failed messages" in the back office as an administrator (table `failed_event` of the service that listens).

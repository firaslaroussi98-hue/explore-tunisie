# Local development

Needs JDK 25, Maven 3.9+, Node 24+ and Docker. On Windows, Docker Desktop needs the "Virtual Machine
Platform" feature.

## 1. Infrastructure

```bash
cd infra/docker-compose
docker compose up -d --wait
```

It works without a `.env` file. Copy `.env.example` to `.env` to change a port or a password.

| Component | Address on the machine | Notes |
| --- | --- | --- |
| PostgreSQL 18 | `localhost:5433` | One database and one user per service |
| Kafka 4.4 | `localhost:29092` | `kafka:9092` between containers |
| Valkey | `localhost:6379` | Sessions and rate limits |
| SeaweedFS | `localhost:8333` | Private documents and photos; keys in `init/storage/s3.json` |
| imgproxy | `localhost:8088` | Resized photos; the gateway serves them at `/images/` |
| Keycloak | http://localhost:8081 | Imports `infra/keycloak/realm-export.json` at the first start |
| ClamAV | `localhost:3310` | Checks every upload. The first start downloads about 300 MB and takes a few minutes; it needs 1 GB of memory. `SCANNER_ENABLED=false` for identity-service and catalog-service works without it |
| Mailpit | http://localhost:8025 | Catches every email |

## 2. Services

Default settings match this infrastructure. Start the gateway and what you need:

```bash
cd backend
mvn -T 1C package -DskipTests
java -jar services/api-gateway/target/api-gateway-0.1.0-SNAPSHOT.jar
java -jar services/catalog-service/target/catalog-service-0.1.0-SNAPSHOT.jar
```

Ports: gateway 8080, catalog 8082, booking 8083, identity 8084, payment 8085, review 8086,
notification 8087. Each service shows its API at `/swagger-ui.html`.

There is no way to switch security off ([ADR-0011](adr/0011-no-security-switch.md)).

## 3. Sites

```bash
cd frontend
npm ci
npm run dev
```

Open http://localhost:8080, not port 3000: login and the API only exist on the gateway. Use Chrome, Edge or Firefox: Safari refuses
secure cookies on `http://localhost`.

## 4. Demo users

| User | Role |
| --- | --- |
| `traveler1` | `TRAVELER` |
| `provider1` | `PROVIDER`, with a `provider_id` |
| `moderator1`, `support1`, `finance1`, `admin1` | `MODERATOR`, `SUPPORT`, `FINANCE`, `ADMIN`; each sets up two-factor authentication at the first login |
| `superadmin1` | `SUPER_ADMIN`: everything of `admin1`, the archive and the history. Two-factor authentication as well |

`provider1` never applied, so identity-service does not know this account and it gets no messages. To see those of a provider, apply with a new
account and approve it as `moderator1`.

The password is `dev-password`. They exist only in the development realm.

# Load, stress and failure tests

They run against a whole running system **that holds no real data**: they create accounts, a provider and bookings.

The gateway must count each simulated visitor alone. Start it with `FORWARD_HEADERS_STRATEGY=framework`, as in production.

```bash
# 1. Accounts, an activity and a date (needs the browser of the end-to-end tests). Writes load/data.json.
cd frontend && npx playwright test -c playwright.load.config.ts

# 2. In Docker, from the root of the repository. On Linux add --network host and use http://localhost:8080.
k6() { docker run --rm -i -v "$PWD/load:/load" -e SITE=${SITE:-http://host.docker.internal:8080} "$@"; }
k6 grafana/k6:2.4.0 run /load/booking-race.js    # 50 people, 20 places, one moment: exactly 20 bookings
k6 grafana/k6:2.4.0 run /load/visit.js           # -e RATE=40 pages a second for a minute
k6 grafana/k6:2.4.0 run /load/stress.js          # -e TOP=300 pages a second, then: does it recover alone?

# 3. 5000 invented activities all over the country, then the searches of a visitor among them.
docker exec -i explore-tunisia-postgres-1 psql -v ON_ERROR_STOP=1 -U etx_admin -d catalog_db < load/many-activities.sql
k6 grafana/k6:2.4.0 run /load/search.js          # -e RATE=30 searches a second for a minute

# 4. Stops each container in turn. Only for a Compose project of your own.
COMPOSE_PROJECT=explore-tunisia node load/failures.mjs
```

A test fails by itself when a limit in its `thresholds` is not kept.
Each preparation is good for one race; `failures.mjs` uses other people of the same preparation, so run it after a new one with
`LOAD_PLACES=100`.

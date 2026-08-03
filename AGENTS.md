# AGENTS.md

## Cursor Cloud specific instructions

This repo is a single Spring Boot (Java 21) service, `user-analytics-service`, backed by
PostgreSQL. It exposes a small REST API for recording logins and querying daily/monthly
unique users. See `README.md` for the endpoint contract and `DESIGN.md` for the schema.

### Services and how to run them

- Build tool is the Maven wrapper `./mvnw` (no system `mvn` is installed). Java 21 is on the VM.
- The update script (`./mvnw -q -B dependency:go-offline`) only refreshes dependencies; it does
  not start anything.

### PostgreSQL (required to run the app; not needed for tests)

- PostgreSQL 16 is installed via apt and persists in the VM snapshot, but the server is **not
  started automatically** on boot. Start it before running the app:
  `sudo pg_ctlcluster 16 main start`
- The `analytics` role (password `analytics`) and `analytics` database already exist and match
  the app defaults in `src/main/resources/application.yml`. Verify with:
  `PGPASSWORD=analytics psql -h localhost -U analytics -d analytics -c '\dt'`
- Flyway creates/migrates the schema automatically on app startup, so no manual migration is needed.

### Run the app (dev mode)

- `./mvnw spring-boot:run` — starts on port 8080 using the localhost Postgres defaults; no env vars
  required in this environment. (Override with `DB_URL`/`DB_USER`/`DB_PASSWORD` to point elsewhere.)
- Health probes: `/actuator/health/liveness` and `/actuator/health/readiness`.
- `scripts/seed.sh` posts sample logins and runs every query — the quickest end-to-end smoke test
  once the app is up.

### Tests

- `./mvnw test` runs unit + web + integration tests. Tests use an embedded PostgreSQL (zonky) that
  starts itself, so **no external database or running server is required** for tests. The linux
  binary resolves transitively; the pom only pins an extra darwin-arm64 binary for local Mac dev.
- One integration test deliberately logs a stack trace while exercising the 500 error handler — a
  stack trace in `./mvnw test` output does not mean the build failed; check the final
  `BUILD SUCCESS` / test counts.

### Lint / build

- There is no separate linter configured; `./mvnw verify` (or `./mvnw package`) compiles and runs
  the test suite.

### Docker (alternative, not used here)

- `docker compose up --build` is the README's primary path, but Docker is **not installed** in this
  environment. The native Postgres + `./mvnw spring-boot:run` path above is the supported dev setup.

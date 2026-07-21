# User Analytics Service

A small backend service that tracks user logins and reports how many unique
users were active on a given day or in a given month. Written in Java 21 with
Spring Boot and PostgreSQL.

The interesting part of the problem is uniqueness: if the same user logs in
twenty times in a day they should still be counted once, and someone who shows
up on ten different days in a month is one monthly user, not ten. The design
below handles that by deduplicating at write time so the read queries stay
cheap.

## Running it

The easiest way is Docker Compose, which starts Postgres and the service
together:

```
docker compose up --build
```

The API is then available on http://localhost:8080 and the schema is created
automatically by Flyway on startup.

If you already have a Postgres running, you can point the app at it and start it
with Maven instead:

```
export DB_URL=jdbc:postgresql://localhost:5432/analytics
export DB_USER=analytics
export DB_PASSWORD=analytics
./mvnw spring-boot:run
```

Running the tests does not need Docker or a running database — an embedded
Postgres is started for the duration of the tests:

```
./mvnw test
```

## Endpoints

There are three endpoints. One records a login, the other two answer the
queries the assignment asks for (`GetDailyUniqueUsers` and
`GetMonthlyUniqueUsers`).

```
POST /events                          record a login
GET  /analytics/daily?date=YYYY-MM-DD  unique users for that day
GET  /analytics/monthly?month=YYYY-MM  unique users for that month
```

For operating the service there are also liveness and readiness probes from
Spring Boot Actuator at `/actuator/health/liveness` and
`/actuator/health/readiness`. The Docker image and Compose file wire these up as
container health checks.

## Sample input and output

### Record a login — `POST /events`

`loginTime` is optional and defaults to the current server time.

Request:

```
curl -i -X POST http://localhost:8080/events \
  -H 'Content-Type: application/json' \
  -d '{"userId":"11111111-1111-1111-1111-111111111111","loginTime":"2026-07-20T08:00:00Z"}'
```

Response — `201 Created` with an empty body:

```
HTTP/1.1 201
```

### Daily unique users — `GET /analytics/daily`

Request:

```
curl "http://localhost:8080/analytics/daily?date=2026-07-20"
```

Response:

```json
{"period":"2026-07-20","uniqueUsers":2}
```

### Monthly unique users — `GET /analytics/monthly`

Request:

```
curl "http://localhost:8080/analytics/monthly?month=2026-07"
```

Response:

```json
{"period":"2026-07","uniqueUsers":3}
```

### Error responses

Errors come back as a consistent JSON body rather than a stack trace. Bad input
is a `400` that names the problem:

```
curl "http://localhost:8080/analytics/daily?date=2026-13-01"
```

```json
{"timestamp":"2026-07-21T07:32:10.123Z","status":400,"error":"Bad Request","message":"Invalid 'date', expected format yyyy-MM-dd: 2026-13-01","path":"/analytics/daily"}
```

An invalid user id on the write path behaves the same way:

```
curl -X POST http://localhost:8080/events -H 'Content-Type: application/json' \
  -d '{"userId":"not-a-uuid","loginTime":"2026-07-20T08:00:00Z"}'
```

```json
{"timestamp":"2026-07-21T07:32:11.456Z","status":400,"error":"Bad Request","message":"'userId' must be a valid UUID: not-a-uuid","path":"/events"}
```

Anything unexpected is a `500` carrying a `traceId` (also logged server-side),
with no internal detail leaked to the caller:

```json
{"timestamp":"2026-07-21T07:32:12.789Z","status":500,"error":"Internal Server Error","message":"An unexpected error occurred. Reference traceId when reporting this.","path":"/analytics/daily","traceId":"e0b2c1a4-..."}
```

Client mistakes and server faults are kept distinct: invalid input never
surfaces as a `500`, and an internal fault is never blamed on the caller as a
`400`.

### Seed script

`scripts/seed.sh` posts a handful of logins and runs all the queries, which is a
quick way to see the whole thing end to end once the service is up:

```
./scripts/seed.sh
```

It targets `http://localhost:8080` by default; point it elsewhere with
`BASE_URL=http://host:port ./scripts/seed.sh`.

## Design decisions and assumptions

- Timestamps are stored as `timestamptz` and every login is attributed to the
  UTC day and month it happened on. This keeps day and month boundaries
  unambiguous. If the business wanted counts in a specific timezone that change
  lives in one place (`TimeBuckets`).
- "Unique" means distinct `user_id`. A monthly count is not the sum of the daily
  counts, since a user active on several days is one unique user for the month.
- `user_id` is a UUID supplied by the caller.
- Recording a login returns `201` and writes to the database synchronously.

The database layout and why it is shaped that way is described in
[DESIGN.md](DESIGN.md), along with a note on how this would scale if ingestion
grew to a very high volume.

## Layout

```
src/main/java/com/shield/analytics
  api          controllers, request/response records, error handling
  error        InvalidRequestException
  service      AnalyticsService
  repository   LoginRepository (JdbcTemplate)
  support      TimeBuckets (date parsing and bucketing)
src/main/resources
  application.yml
  db/migration  Flyway schema
src/test/java   unit, integration and web tests
```

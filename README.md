# Audit Service (demoRGS)

An append-only audit log of all bets, so that every game round can be reconstructed later.
It is part of demoRGS, the migration of a monolith to Spring Boot microservices.

The service reads bet events from Kafka, stores them in PostgreSQL and exposes a read-only API.
It is not part of the betting flow: if it is down, betting continues, and on restart it
resumes from the last committed offset.

## Architecture

```
Bet Ledger ──> Kafka topic `bets` ──> Audit (group `audit`) ──> PostgreSQL `audit.bet_audit`
                                        │                             │
                                        └─ invalid ──> `bets.DLT`     └─ GET /api/v1/audit/bets/{betId}
```

Bet Ledger is not finished yet, so messages are currently sent by hand. Audit calls no other services.

- **Events:** `bet.placed` and `bet.settled`, JSON without type headers. `eventId`, `eventType`,
  `occurredAt` and `betId` are required.
- **API:** `GET /api/v1/audit/bets/{betId}` returns the events of a bet ordered by `recorded_at`.
  Errors are `{"code": ..., "message": ...}`: 404 `AUDIT_NOT_FOUND`, 400 `INVALID_PARAMETER`.
  The API has no authentication yet.
- **Actuator:** only `health`, `info` and `prometheus`.
- **Metrics:** `audit_events_saved_total`, `audit_events_duplicate_total`, `audit_events_dlt_total`
  and the Kafka consumer metrics (lag: `kafka_consumer_fetch_manager_records_lag`).

## Tech stack

Java 25, Spring Boot 4.1, Spring for Apache Kafka, Spring JDBC and JPA, Jackson 3, PostgreSQL 18,
Flyway, Micrometer with Prometheus, Maven, JUnit and Testcontainers.

## Running locally

You need JDK 25, Docker and a local PostgreSQL.

### 1. Kafka (start it before the service)

```bash
docker run -d --name kafka -p 9092:9092 apache/kafka:4.3.1
```

The service creates the topics `bets` and `bets.DLT` (3 partitions each) if they are missing.

### 2. PostgreSQL

Run once, as a superuser:

```sql
CREATE USER audit_user WITH PASSWORD 'choose-a-password';
CREATE DATABASE demorng_db;
\c demorng_db
CREATE SCHEMA audit AUTHORIZATION audit_user;
ALTER ROLE audit_user SET search_path = audit;
```

Flyway creates the table when the service starts.

### 3. The service

`DB_PASSWORD` has no default. Set it to the password of `audit_user`.

```bash
DB_PASSWORD=choose-a-password ./mvnw spring-boot:run
```

```powershell
$env:DB_PASSWORD = "choose-a-password"; .\mvnw.cmd spring-boot:run
```

It listens on port 7779. Other settings, with their defaults: `DB_HOST` (`localhost`),
`DB_PORT` (`5432`), `DB_NAME` (`demorng_db`), `DB_USERNAME` (`audit_user`),
`KAFKA_BOOTSTRAP_SERVERS` (`localhost:9092`). See `src/main/resources/application.yaml`.

To run without a local Kafka and PostgreSQL, use Testcontainers: `./mvnw spring-boot:test-run`.

## Sending a test message

Open a producer (the key is the `betId`, separated from the value by `|`):

```bash
docker exec -it kafka /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server localhost:9092 --topic bets \
  --reader-property parse.key=true --reader-property "key.separator=|"
```

Paste one line, then exit with `Ctrl+C`:

```
11111111-1111-1111-1111-111111111111|{"eventId":"22222222-2222-2222-2222-222222222222","eventType":"bet.placed","occurredAt":"2026-01-01T10:00:00Z","betId":"11111111-1111-1111-1111-111111111111","stake":10.50,"currency":"EUR"}
```

Then read it back:

```bash
curl http://localhost:7779/api/v1/audit/bets/11111111-1111-1111-1111-111111111111
```

The row is permanent, because the table is append-only.

## Tests

Docker must be running. Testcontainers starts its own Kafka and PostgreSQL.

```bash
./mvnw test
./mvnw test -Dtest=BetEventConsumerTest
```

## Design decisions

- **Append-only is enforced in the database**, not just in code: a trigger blocks `UPDATE`,
  `DELETE` and `TRUNCATE`.
- **Idempotency on `event_id`** with `ON CONFLICT DO NOTHING`, because Kafka delivers at least once.
- **The full message is stored as JSONB**, so new fields from Bet Ledger need no migration.
- **Invalid messages are retried and then sent to `bets.DLT`**, so they never block a partition.
  Database outages are different: the message is retried until it can be stored.
- **`betId` is the message key**, so events of the same bet keep their order.

## How I used AI

I built this service with Claude Code:

- A `CLAUDE.md` and a [project brief](docs/audit-brief.md) gave it the context and rules.
- Project permissions (`.claude/settings.json`) limit what it may do without asking.
- I used plan mode to agree on the approach before the database schema was implemented, and
  described each later feature as a written task list.
- Each feature had its own branch and pull request.

I made the design decisions and reviewed every change.

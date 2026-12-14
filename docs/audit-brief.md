# Audit Service — Brief (demoRGS)

## What it is
A microservice that keeps an **append-only** log of all bets in the platform
(regulatory requirement: every game round must be reconstructable later).
Project: demoRGS (migration of the Marlipin RGS monolith to Spring Boot microservices),
folder `demo_RNG/`.

## How it works
- **Pure Kafka consumer**: reads topic `bets`, consumer group `audit`.
- **Not in the betting flow**: if Audit is down, betting continues;
  on restart it resumes from the last committed offset.
- **Calls no other services** (no REST clients).
- The message producer is **Bet Ledger** (not finished yet), so Audit is tested
  by sending messages manually (`kafka-console-producer` or Kafka UI).

## Kafka
- 1 topic `bets`, 3 partitions, replication factor 1 locally.
- Message key = `betId` (guarantees `bet.placed` → `bet.settled` order per round).
- Value = JSON, field `eventType` = `bet.placed` | `bet.settled`.
- No type headers (`spring.json.add.type.headers=false`), no Schema Registry.
- Invalid (poison) messages: a few retries, then sent to topic `bets.DLT` and logged.
- Kafka runs locally in Docker Compose (`apache/kafka`, KRaft, port 9092, with a volume),
  in `demo_RNG/infra/kafka/`. **It must be started before Audit.**

## `BetEvent` message
- Required: `eventId` UUID, `eventType`, `occurredAt` Instant, `betId` UUID.
- Other fields: `playerId` String(64), `siteId` int, `gameId` int, `currency` CHAR(3),
  `stake`, `winAmount` (null when placed), `status`, `transactionId` (optional).
- Any extra fields (e.g. `engine`, `publicState`) are kept only in `payload` (JSONB),
  so new fields from Bet Ledger need no migration.

## Database
- Postgres `demorng_db`, schema `audit`, one user `audit_user` (owner of the schema,
  `search_path` = `audit`), used by both Flyway and the application.
- Table `audit.bet_audit`:
  `id` BIGSERIAL PK, `event_id` UUID NOT NULL UNIQUE, `bet_id` UUID NOT NULL,
  `event_type` VARCHAR(20) NOT NULL, `payload` JSONB NOT NULL,
  `recorded_at` TIMESTAMP DEFAULT NOW().
- **INSERT only**: a database trigger rejects any UPDATE, DELETE or TRUNCATE on `bet_audit`
  (created in the Flyway migration).
- Index on `bet_id` (used by the read endpoint).
- Idempotency: Kafka is at-least-once, so inserts use
  `ON CONFLICT (event_id) DO NOTHING`.
- Credentials come from environment variables (`${DB_PASSWORD:...}`);
  real passwords are never committed.

## API
- `GET /api/v1/audit/bets/{betId}` — read-only, returns all audit events of a bet
  in order (reconstructs a game round).
- Errors use `ApiError` with a `code` field.

## Technical
- Port **7779**, package `com.demorgs.audit`, Java 25, Spring Boot 4.1.x, Maven.
- Dependencies: Spring Web, Spring for Apache Kafka, Spring Data JPA, PostgreSQL Driver,
  Flyway (+ flyway-database-postgresql), Actuator, Prometheus, Validation, Testcontainers.
- Conventions: records, constructor injection, Flyway + `ddl-auto: validate`,
  config `${ENV:default}`, actuator endpoints `health, info, prometheus`.
- Useful metrics: messages consumed, errors, consumer lag (for Grafana).
- No Kubernetes and no CI/CD for this project.

## Decisions
1. `BetEvent` fields: see the `BetEvent` section.
2. Idempotency key: UNIQUE on `event_id`.
3. Read endpoint `GET /api/v1/audit/bets/{betId}`: yes (read-only).
4. Invalid (poison) messages: retries, then topic `bets.DLT` + log.
5. DB users: a single user; append-only enforced by a trigger.

## Status
- Done: project generated, Claude Code configured, database and user created,
  Flyway migration `V1__create_bet_audit.sql`, Kafka consumer with `bets.DLT`.
- Database failures are retried until the insert succeeds; only invalid messages go to `bets.DLT`.
- Done: read endpoint `GET /api/v1/audit/bets/{betId}`.
- Done: actuator limited to `health, info, prometheus`; metrics `audit.events.saved`,
  `audit.events.duplicate`, `audit.events.dlt` and Kafka consumer metrics (including lag).
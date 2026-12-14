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

## Kafka (decided)
- 1 topic `bets`, 3 partitions, replication factor 1 locally.
- Message key = `betId` (guarantees `bet.placed` → `bet.settled` order per round).
- Value = JSON, field `eventType` = `bet.placed` | `bet.settled`.
- No type headers (`spring.json.add.type.headers=false`), no Schema Registry.
- Kafka runs locally in Docker Compose (`apache/kafka`, KRaft, port 9092, with a volume),
  in `demo_RNG/infra/kafka/`. **It must be started before Audit.**

## `BetEvent` message (DRAFT — to be fixed before coding)
`eventId` UUID, `eventType`, `occurredAt` Instant, `betId` UUID, `playerId` String(64),
`siteId` int, `gameId` int, `currency` CHAR(3), `stake`, `winAmount` (null when placed), `status`.
Open: include `transactionId`, `engine`, `publicState`?

## Database
- Postgres `demorng_db`, schema `audit`, user `audit_user` (created manually).
- Table `audit.bet_audit`:
  `id` BIGSERIAL PK, `bet_id` UUID NOT NULL, `event_type` VARCHAR(20) NOT NULL,
  `payload` JSONB NOT NULL, `recorded_at` TIMESTAMP DEFAULT NOW().
- **INSERT only** (no UPDATE/DELETE) — can be enforced with GRANT INSERT/SELECT only.
- Kafka is at-least-once, so the same message can arrive twice → inserts must be
  idempotent (UNIQUE on `eventId` or on `(bet_id, event_type)`) — **to be decided**.

## Technical
- Port **7779**, package `com.demorgs.audit`, Java 25, Spring Boot 4.1.x, Maven.
- Dependencies: Spring Web, Spring for Apache Kafka, Spring Data JPA, PostgreSQL Driver,
  Flyway (+ flyway-database-postgresql), Actuator, Prometheus, Validation, Testcontainers.
- Same conventions as the other microservices: records, constructor injection,
  `ApiError` with a `code` field, Flyway + `ddl-auto: validate`, config `${ENV:default}`,
  actuator endpoints `health, info, prometheus`.
- Useful metrics: messages consumed, errors, consumer lag (for Grafana).
- No Kubernetes and no CI/CD for this project.

## Open decisions
1. Final fields of `BetEvent`.
2. Idempotency key (`eventId` vs `bet_id` + `event_type`).
3. Read endpoint `GET /api/v1/audit/bets/{betId}` — yes/no.
4. Invalid (poison) messages: after N retries → topic `bets.DLT` + log?
5. DB users: Flyway runs with a separate user (owner of schema `audit`),
   the application with `audit_user` (INSERT/SELECT only)?

## Status
Nothing implemented yet. Order: Kafka in Docker Compose → fix `BetEvent` → Audit.
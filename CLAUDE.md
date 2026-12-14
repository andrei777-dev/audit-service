# CLAUDE.md

This file provides guidance to Claude Code when working with code in this repository.
Full context and open decisions: @docs/audit-brief.md

## Commands

```bash
./mvnw clean package          # Build
./mvnw spring-boot:run        # Run (requires external Postgres + Kafka)
./mvnw spring-boot:test-run   # Run with Testcontainers (Postgres + Kafka in Docker)
./mvnw test                   # All tests (Docker must be running)
./mvnw test -Dtest=ClassName  # Single test class
```

## Architecture

Spring Boot 4.1 / Java 25 microservice: append-only audit log of all bets,
part of the demoRGS monolith-to-microservices migration.

- **Kafka**: pure consumer of topic `bets`, consumer group `audit`.
  Messages come from Bet Ledger. No REST clients to other services.
- **PostgreSQL**: schema `audit`, table `bet_audit`, managed only by Flyway
  (`src/main/resources/db/migration/`), with `ddl-auto: validate`.
- **Actuator + Prometheus**: `health`, `info`, `prometheus` endpoints.
- **Tests**: `TestcontainersConfiguration` provides Postgres and Kafka
  via `@ServiceConnection`. Only Docker is needed.

## Rules

- `bet_audit` is INSERT-only. Never write UPDATE or DELETE.
- Inserts must be idempotent (Kafka is at-least-once).
- This is Spring Boot 4, not Boot 3: Jackson 3 (`tools.jackson`), modular starters.
- Records for DTOs and events; constructor injection only.
- Config via `${ENV:default}`; server port 7779.
- Every feature comes with tests.

## Workflow

- Small steps; propose a plan before changes.
- Do not add dependencies without asking.
- Do not decide open questions from the brief without asking me.
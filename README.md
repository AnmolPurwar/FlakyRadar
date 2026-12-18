# FlakyRadar

**Intelligent Selenium test health and flakiness analytics.**

A Selenium 4 + TestNG framework that records its own execution history at the *attempt* level, sends it to a
Spring Boot API backed by PostgreSQL, detects flaky tests with rule-based metrics, clusters failures by
signature, and shows the results in a small dashboard. Test target: [SauceDemo](https://www.saucedemo.com).

> Status: **Phase 0 (foundations)**: repo skeleton and design docs. No application code yet.

## Design docs

- [Architecture](docs/architecture.md): components, data flow, scope, limitations
- [Database schema](docs/schema.md): DDL, rationale, index-to-query map
- [API contract](docs/api-contract.md): ingest + read endpoints, idempotency, fingerprinting rules
- [Flakiness metrics](docs/metrics.md): formulas, classification, Wilson ranking, ground-truth validation
- [Roadmap](docs/roadmap.md): milestones and acceptance criteria per phase
- [ADRs](docs/adr/README.md): why each major decision was made

## Modules

| Path | What it is |
|---|---|
| `flakyradar-client/` | Reusable TestNG library: retry analyzer + listener, one JSON batch per run |
| `e2e-tests/` | Selenium + TestNG suite against SauceDemo |
| `flakyradar-api/` | Spring Boot ingest + analytics API (port 8085), Flyway, PostgreSQL |
| `dashboard/` | React + Vite + TypeScript dashboard (Phase 7) |
| `docker/` | Compose files for Selenium Grid and services, used in CI |
| `scripts/` | Helper scripts |
| `docs/` | Architecture, schema, API contract, metrics, roadmap, ADRs |

## Build

Requires **JDK 21**. Maven isn't needed: the wrapper downloads the pinned version.

```bash
./mvnw verify        # macOS / Linux / CI
mvnw.cmd verify      # Windows
```

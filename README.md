# FlakyRadar

[![e2e](https://github.com/AnmolPurwar/FlakyRadar/actions/workflows/e2e.yml/badge.svg)](https://github.com/AnmolPurwar/FlakyRadar/actions/workflows/e2e.yml)
[![Allure report](https://img.shields.io/badge/Allure-latest%20report-orange)](https://anmolpurwar.github.io/FlakyRadar/)

**Intelligent Selenium test health and flakiness analytics.**

A Selenium 4 + TestNG framework that records its own execution history at the *attempt* level, sends it to a
Spring Boot API backed by PostgreSQL, detects flaky tests with rule-based metrics, clusters failures by
signature, and shows the results in a small dashboard. Test target: [SauceDemo](https://www.saucedemo.com).

> Status: **Milestone M1 in progress.** Done: design docs (Phase 0), Selenium framework with 5 tests (Phase 1),
> CI on Selenium Grid with the Allure report on GitHub Pages (Phase 2). Next: the `flakyradar-client` listener (Phase 3).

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

## Build and run

Requires **JDK 21**. Maven isn't needed: the wrapper downloads the pinned version. Chrome isn't needed either:
Selenium Manager downloads Chrome for Testing on the first run.

```bash
./mvnw verify                          # macOS / Linux / CI: build + run everything
mvnw.cmd test -pl e2e-tests            # Windows: run the UI suite (4 parallel headless browsers)
mvnw.cmd test -pl e2e-tests -Dheadless=false     # watch the browsers
mvnw.cmd test -pl e2e-tests -Dgrid.url=http://localhost:4444   # run on a Selenium Grid
```

Any setting in `e2e-tests/src/main/resources/e2e.properties` can be overridden with `-Dkey=value` or an
environment variable `FR_KEY_NAME` (e.g. `FR_GRID_URL`).

**Allure report (Windows):** after a test run, `powershell -ExecutionPolicy Bypass -File scripts\allure-report.ps1`
builds and opens a single-file report.

**Reporting demo:** a deliberately failing test (excluded by default) shows the screenshot-on-failure attachment:
`mvnw.cmd clean test -pl e2e-tests -Dtestng.suite=src/test/resources/testng-demo-failure.xml`

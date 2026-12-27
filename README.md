# FlakyRadar

[![e2e](https://github.com/AnmolPurwar/FlakyRadar/actions/workflows/e2e.yml/badge.svg)](https://github.com/AnmolPurwar/FlakyRadar/actions/workflows/e2e.yml)
[![Dashboard](https://img.shields.io/badge/dashboard-live-blue)](https://anmolpurwar.github.io/FlakyRadar/)
[![Allure report](https://img.shields.io/badge/Allure-latest%20report-orange)](https://anmolpurwar.github.io/FlakyRadar/allure/)

**Intelligent Selenium test health and flakiness analytics.**

A Selenium 4 + TestNG framework that records its own execution history at the *attempt* level, sends it to a
Spring Boot API backed by PostgreSQL, detects flaky tests with rule-based metrics, clusters failures by
signature, and shows the results in a small dashboard. Test target: [SauceDemo](https://www.saucedemo.com).

> Status: **Milestone M1 reached.** Every CI run sends its attempt-level results through the ingest API into
> PostgreSQL, and the workflow checks the stored rows. Done: design docs (Phase 0), Selenium framework (Phase 1),
> CI on Selenium Grid with the Allure report on GitHub Pages (Phase 2), `flakyradar-client` attempt-level
> recording with retries (Phase 3), Flyway schema + idempotent ingest API (Phase 4).
> Analytics API done (Phase 6): flake rate, flip rate, hard-failure rate, retry cost, classification and
> Wilson ranking, all verified against hand-computed fixtures. Dashboard done (Phase 7): overview, test list and
> per-test attempt timeline on [GitHub Pages](https://anmolpurwar.github.io/FlakyRadar/). Waiting on: Render + Neon
> setup so nightly data accumulates and the dashboard shows it (Phase 5, [deployment guide](docs/deployment.md)).

## Why attempt-level data matters

The same run of a deliberately failing test, as two tools see it:

| Surefire / standard TestNG report | FlakyRadar |
|---|---|
| `Tests run: 3, Failures: 1, Skipped: 2` | attempt **#1 FAILED**, **#2 FAILED**, **#3 FAILED** (each with its exception) |

TestNG reports a retried attempt as *skipped*, so a test that fails and then passes on retry looks perfectly green.
FlakyRadar records it as **FAILED → PASSED**, which is exactly the signal for flakiness.

## Using `flakyradar-client` in a TestNG suite

```xml
<listeners>
    <listener class-name="io.github.anmolpurwar.flakyradar.client.FlakyRadarListener"/>
</listeners>
```

That's all the setup: every `@Test` gets a retry analyzer, and every attempt is written to
`target/flakyradar-results/run-<time>-<uuid>.json` (the [ingest format](docs/api-contract.md)).

| Setting (`-Dflakyradar.<key>` or env `FLAKYRADAR_<KEY>`) | Default |
|---|---|
| `max-retries` | `2` (`0` disables retries) |
| `output-dir` | `target/flakyradar-results` |
| `environment`, `browser` | none (free-form metadata) |
| `trigger` | detected: GitHub Actions push/PR → `push`, schedule → `nightly`, manual → `manual`, otherwise `local` |
| `api-url`, `api-key` | none. When `api-url` is set, the run is **also** POSTed to the API (the file is always written) |

Mark ground-truth flaky tests with `@Synthetic` so they're excluded from real metrics.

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
| `dashboard/` | React + Vite + TypeScript dashboard on GitHub Pages ([README](dashboard/README.md)) |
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

**Ingest API (local):** needs a PostgreSQL database `flakyradar` (owner/password `flakyradar`). Create it once with
`psql -U postgres -f scripts/create-local-db.sql`, then:

```powershell
$env:FLAKYRADAR_API_KEY = "dev-key"
mvnw.cmd package -pl flakyradar-api -am -DskipTests
java -jar flakyradar-api\target\flakyradar-api-0.1.0-SNAPSHOT.jar        # http://localhost:8085/actuator/health

# second terminal: run the UI suite and send the results to the API
$env:FLAKYRADAR_API_URL = "http://localhost:8085"; $env:FLAKYRADAR_API_KEY = "dev-key"
mvnw.cmd test -pl e2e-tests
```

Flyway creates the tables on startup. API tests (`mvnw.cmd test -pl flakyradar-api`) need no database: they start
an embedded PostgreSQL 16.

**Dashboard (local):** with the API running as above, see [dashboard/README.md](dashboard/README.md)
(`npm run dev` → http://localhost:5173). `scripts/demo-data.sql` fills a local database with 40 days of realistic
history for trying it out.

**Reporting demo:** a deliberately failing test (excluded by default) shows the screenshot-on-failure attachment:
`mvnw.cmd clean test -pl e2e-tests -Dtestng.suite=src/test/resources/testng-demo-failure.xml`

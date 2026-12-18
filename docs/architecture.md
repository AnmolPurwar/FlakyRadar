# FlakyRadar: Architecture

## 1. Problem

UI test suites get flaky: a test fails, gets retried, passes, and the build goes green. Most CI setups keep only
the **final** status, so this signal disappears. Teams lose trust in the suite, and CI minutes are wasted on
retries nobody measures.

FlakyRadar records **every attempt** of every test, keeps the history in PostgreSQL, and answers:

- Which tests are flaky, broken or stable, and **how sure are we**?
- Which failures share a root cause (failure clusters)?
- How much CI time do retries cost?

## 2. System overview

```mermaid
flowchart LR
    subgraph CI["GitHub Actions (push + nightly)"]
        T["e2e-tests<br/>TestNG + Selenium"] --> C["flakyradar-client<br/>retry analyzer + listener"]
        T -- WebDriver --> G["Selenium Grid<br/>(service container)"]
    end
    G --> S["SauceDemo<br/>(app under test)"]
    C -- "HTTPS POST /api/v1/runs<br/>1 JSON batch per run, X-API-Key" --> A["flakyradar-api<br/>Spring Boot :8085"]
    C -. "fallback: local JSON file" .-> F[("flakyradar-results/")]
    A -- "JPA writes / native SQL reads" --> P[("PostgreSQL")]
    D["dashboard<br/>React + Vite + TS"] -- "REST GET" --> A
    T -. "per-run report" .-> AL["Allure report<br/>(GitHub Pages)"]
```

| Component | Responsibility | Phase |
|---|---|---|
| `e2e-tests` | Selenium 4 + TestNG suite against SauceDemo. Page Objects, config, ThreadLocal driver, parallel runs, Allure steps + screenshots. | 1 |
| `flakyradar-client` | Reusable TestNG library: retry analyzer + listener. Builds an attempt-level model of the run, serializes it **once**, POSTs it, and writes a JSON file if the API can't be reached. | 3 |
| `flakyradar-api` | Spring Boot. Validates and ingests batches (idempotent), fingerprints failures, computes metrics with SQL, serves the dashboard. | 4, 6 |
| PostgreSQL | Source of truth. Schema managed by Flyway. | 4 |
| `dashboard` | 3 pages: Overview (KPIs + top failure clusters), Flaky tests, Test detail. | 7 |
| GitHub Actions | Push workflow (fast feedback) + nightly workflow (data accumulation). Runs Selenium Grid as a service container. | 2, 5 |

## 3. Data flow of one run

1. TestNG starts. The client generates a `runUuid` and captures run metadata (git SHA, branch, trigger, browser, threads).
2. Each test **attempt** is recorded: status, timing, thread and exception details. TestNG reports a retried attempt
   as `SKIPPED`; the client corrects it to `FAILED` (see [ADR-0002](adr/0002-attempt-level-storage.md)).
3. At the end of the suite the client serializes the batch **once** and POSTs it. On a network error it retries
   with the **same bytes** (idempotency, [ADR-0009](adr/0009-idempotent-ingest-with-request-hash.md)), then falls back
   to a local JSON file.
4. The API, in one transaction, upserts `test_case` rows, computes the `parameters_hash`, fingerprint + category and
   truncated stack trace, then inserts the run and its executions.
5. The read endpoints compute metrics with SQL over each test's last N CI runs. The dashboard renders them.

## 4. Key decisions (details in ADRs)

| # | Decision |
|---|---|
| [0001](adr/0001-listener-posts-to-api.md) | The listener sends to a REST API instead of writing to the DB |
| [0002](adr/0002-attempt-level-storage.md) | Store every attempt, not just the final status |
| [0003](adr/0003-server-side-fingerprinting.md) | Failure fingerprinting happens on the server and can be reprocessed |
| [0004](adr/0004-jpa-writes-native-sql-analytics.md) | JPA for writes, native SQL for analytics |
| [0005](adr/0005-embedded-postgres-for-tests.md) | Embedded PostgreSQL for integration tests |
| [0006](adr/0006-grid-in-ci-only.md) | Selenium Grid in CI only; direct ChromeDriver locally |
| [0007](adr/0007-toolchain.md) | JDK 21 + Maven Wrapper; Windows dev, Linux CI |
| [0008](adr/0008-allure-for-per-run-reports.md) | Allure for per-run reports; FlakyRadar for cross-run analytics |
| [0009](adr/0009-idempotent-ingest-with-request-hash.md) | Idempotent ingest: `runUuid` + request hash, 409 on mismatch |

## 5. Scope (decided in Phase 0)

**In v1:** attempt-level capture, idempotent ingest, failure clustering, 4 metrics (flake rate, hard failure rate,
flip rate, retry cost), classification, Wilson ranking, 3-page dashboard, Grid in CI, Allure, nightly CI, synthetic
ground-truth tests.

**Deferred to v2:** same-commit flake detection, p50/p95 duration variability, impact score, failure concentration,
rollup tables (only once a query is measurably slow), multiple API keys / users.

**Deliberately simple:**
- One static API key (environment variable, checked by a servlet filter). Read endpoints are open because they serve read-only demo data.
- Rule-based fingerprinting (normalize, then SHA-256). No ML clustering.

## 6. Environments

| | Local (Windows laptop) | CI (GitHub Actions, Ubuntu) | Hosted |
|---|---|---|---|
| Browser | Chrome for Testing via Selenium Manager | Selenium Grid service container | n/a |
| Database | PostgreSQL 16 (service, manual start); embedded Postgres in tests | Embedded Postgres in tests | Neon (free tier) |
| API | `localhost:8085` | Started only for integration tests | Render (free tier, built from Dockerfile) |
| Metrics include | n/a (local runs are stored but excluded from metrics) | push / nightly / manual runs | n/a |

Port 8085 was chosen because 8080 is often taken (locally by an Oracle listener).

## 7. Known limitations (kept up to date)

- SauceDemo is a stable demo app, so most real flakiness will come from timing and infrastructure, and from the
  synthetic tests. That's why ground-truth validation matters.
- Render's free tier sleeps when idle. The first nightly POST may hit a cold start, so the client's timeout and
  retry must allow for it.
- Metrics are rule-based with fixed thresholds. They're tuned against synthetic tests, which may not represent every
  real-world flake pattern.

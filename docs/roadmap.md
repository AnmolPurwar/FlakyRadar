# FlakyRadar: Roadmap and acceptance criteria

Approach: **thin vertical slice first**, then widen. CI starts early so nightly data accumulates as soon as possible.

## Milestones

| Milestone | Phases | Outcome | Est. |
|---|---|---|---|
| **M1: Walking skeleton** | 1 (5 tests) → 2 → 3 → 4 | A CI run on push produces rows in Postgres | ~3 wks |
| **M2: Data flowing** | 5 | Hosted API + DB; nightly runs incl. synthetic tests accumulate automatically | ~2 wks |
| **M3: Insights** | 1 (widen to 15+) → 6 → 7 | Metrics, classification and a 3-page dashboard on live data | ~3 wks |
| **M4: Story** | 8 | Precision/recall, before/after fix, README + demo | ~1 wk |

**MVP = M1 + M2.** It's a credible project on its own; everything after adds depth.

## Phases and acceptance criteria

### Phase 0: Foundations ✅ in review
- Repo skeleton (multi-module Maven, wrapper pinned to 3.9.16, JDK 21 enforced), design docs, ADRs.
- **Done when:** `mvnw validate` is green; docs reviewed and committed.

### Phase 1: Framework core
- Page Objects (login, inventory, cart, checkout); typed config (file + system-property overrides); ThreadLocal
  WebDriver; explicit waits only; parallel TestNG; Allure (steps + screenshot on failure).
- Starts with **5 tests** (M1) and grows to **15+** (M3).
- **Done when:**
  - [x] The suite passes **3 consecutive runs** locally with 4 parallel threads *(M1 slice, 5 tests, 2026-12-18; re-check at 15+)*
  - [x] No `Thread.sleep` in test code, enforced by an automated check in the build (ArchUnit `NoSleepRuleTest`; verified to fail on a planted sleep)
  - [x] A deliberately failing test shows a screenshot in the Allure report (`testng-demo-failure.xml`)
  - [ ] Widened to 15+ tests (M3)

### Phase 2: CI + Selenium Grid
- GitHub Actions workflow on push; Selenium Grid as a service container; `RemoteWebDriver` selected by config;
  Allure report published to GitHub Pages.
- **Done when:**
  - [x] A push triggers a green workflow running on the Grid *(first run green, 2026-12-18; Grid log shows one session per test)*
  - [x] The same code runs locally (ChromeDriver) and in CI (Grid), switched only by configuration (`FR_GRID_URL`)
  - [x] Allure report published to GitHub Pages on every push to `main`, also when tests fail

### Phase 3: Client library (`flakyradar-client`)
- Retry analyzer, listener, attempt model, single serialization, JSON file output.
- **Done when:** *(all met 2026-12-18; 21 client tests, verified to fail when the SKIPPED fix is removed)*
  - [x] A retried-then-passed test is recorded as **FAILED (1), PASSED (2)**, not SKIPPED
  - [x] With 4 threads, recorded attempts = TestNG's reported attempts (no lost or duplicate records)
  - [x] Data-provider invocations are recorded as separate tests (different `parameters`)
  - [x] Output JSON matches the [API contract](api-contract.md) (checked by a unit test against a fixture)

### Phase 4: Schema + ingest API
- Flyway `V1__init.sql`, ingest endpoint, validation, fingerprinting, truncation, idempotency, API-key filter,
  embedded-Postgres integration tests.
- **Done when:**
  - [x] Flyway V1 applies to an empty database
  - [x] Ingesting a fixture produces the **exact expected row counts** in every table
  - [x] Replay → `200`, no new rows; changed body, same `runUuid` → `409`; bad key → `401`; invalid → `400` problem+json
  - [x] Fingerprinting unit tests: the same failure with different ids/numbers → same fingerprint; different exception → different fingerprint
  - [x] ✅ **M1:** a real test run (local and CI) produces rows in Postgres

### Phase 5: Hosting + nightly
- API deployed to Render (Dockerfile), Neon Postgres, nightly workflow, synthetic flaky tests, secrets in GitHub.
- Setup guide: [deployment.md](deployment.md). Decision: [ADR-0011](adr/0011-free-tier-hosting-render-neon.md).
- **Done when:**
  - [x] Synthetic ground-truth tests (metrics.md §5) with reproducible per-run seeds; run only in the nightly suite
  - [x] API Docker image builds and passes a smoke test in CI under free-tier limits (0.1 CPU, 512 MB)
  - [x] Nightly workflow: wakes the API, posts results, fails only on real test failures, verifies the run was stored
  - [ ] Render + Neon set up, first nightly run stored in the hosted DB
  - [ ] **7 consecutive nightly runs** ingested into the hosted DB with no manual steps
  - [ ] No secrets in the repo (API key and DB URL only as GitHub/Render secrets)

### Phase 6: Analytics
- `v_final_outcome`, metric SQL, classification, Wilson ranking, read endpoints.
- **Done when:**
  - [x] Fixture dataset with hand-computed values (incl. the [worked example](metrics.md#worked-example)): tests assert **every metric and class exactly**
  - [x] Edge cases covered: n < 10, all-skipped runs, last-5-failed, synthetic excluded, local runs excluded
  - [x] Each read endpoint responds in < 300 ms on 30+ days of data (measured with `EXPLAIN ANALYZE` where it isn't)

### Phase 7: Dashboard
- React + Vite + TypeScript: Overview (KPIs + top clusters), Flaky tests, Test detail.
- **Done when:**
  - [ ] All 3 pages render live hosted data (verified against a local API with demo data; hosted data waits on Phase 5)
  - [x] Loading, empty and error states are handled (component tests for each page, MSW fake API)
  - [x] Deployed and linked from the README (GitHub Pages root; Allure moved to `/allure/`, [ADR-0013](adr/0013-dashboard-stack-and-hosting.md))

### Phase 8: Polish
- **Done when:**
  - [ ] Precision and recall published in [metrics.md §7](metrics.md#7-results-and-limitations)
  - [ ] Top 3 real flaky tests fixed, with a measured before/after flake rate
  - [ ] README: architecture diagram, dashboard GIF, how to run, **known limitations**
  - [ ] 2-minute demo video

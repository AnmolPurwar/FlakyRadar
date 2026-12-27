# FlakyRadar: Flakiness metrics (v1)

## 1. Definitions

- **Attempt**: one execution of a test method (one `test_execution` row).
- **Run of a test**: all attempts of one test in one suite run. Its **final status** is the status of its
  highest attempt (`v_final_outcome`).
- **Window**: a test's most recent **N runs** that (a) came from CI (`trigger IN ('push','nightly','manual')`) and
  (b) didn't end `SKIPPED`. Default N = 30. Local runs are stored but never counted: failures during development aren't flakiness.
  Runs ending `SKIPPED` (e.g. a dependency failed) say nothing about the test itself.
- `n` = number of runs in the window. Runs are ordered by `test_run.started_at`.

## 2. Metrics

| Metric | Formula | Catches |
|---|---|---|
| **Flake rate** | `count(final = PASSED AND attempts > 1) / n` | "Failed, passed on retry." This is invisible when only final results are stored. |
| **Hard failure rate** | `count(final = FAILED) / n` | Failures that survived every retry |
| **Flip rate** | `count(final_i ≠ final_{i-1}, i = 2..n) / (n − 1)` (0 when n < 2) | Instability **across** runs, which matters when retries are disabled or used up |
| **Retry cost** | `sum(duration_ms)` of every attempt that is **not** its run's final attempt and has `status = FAILED` | Business impact: CI time spent on attempts that got retried |

Notes:
- Retry cost includes wasted retries of tests that failed anyway (attempts 1..k−1 of a hard failure).
- The overview's **overall flake rate** = Σ flaky-passed runs / Σ runs across non-synthetic tests in the window.

### Worked example

One test, 10 CI runs (oldest → newest), max retries = 2:

| Run | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| Attempts | P | F,P | P | P | F,F,F | P | P | F,P | P | P |
| Final | P | P | P | P | **F** | P | P | P | P | P |

- Flake rate = 2 (runs 2, 8) / 10 = **0.20**
- Hard failure rate = 1 / 10 = **0.10**
- Flip rate = 2 (4→5, 5→6) / 9 = **0.22**
- Retry cost = the first F in run 2 + the first two Fs in run 5 + the first F in run 8
- Classification: n = 10 ≥ 10; last 5 aren't all FAILED; flake rate 0.20 ≥ 0.05 → **FLAKY**

This exact dataset becomes a fixture in the Phase 6 SQL tests.

## 3. Classification

Evaluated top to bottom; the first match wins.

| # | Class | Rule (default thresholds) | Config key |
|---|---|---|---|
| 1 | `INSUFFICIENT_DATA` | `n < 10` | `flakyradar.metrics.min-runs` |
| 2 | `BROKEN` | the latest 5 runs in the window all ended `FAILED` | `flakyradar.metrics.broken-streak` |
| 3 | `FLAKY` | flake rate ≥ 0.05 **or** flip rate ≥ 0.10 | `flakyradar.metrics.flake-rate-threshold`, `flip-rate-threshold` |
| 4 | `STABLE` | otherwise | n/a |

Window size: `flakyradar.metrics.window` (default 30).

Why `BROKEN` is checked before `FLAKY`: a test that was stable for 25 runs and then failed 5 times has a high
flip rate, but it isn't flaky. Something changed (the app or the test), and it needs a fix, not a retry.

## 4. Ranking: Wilson score lower bound

Raw rates let small samples win: 2 out of 10 (20%) would outrank 12 out of 100 (12%), even though we're much less
sure about the first. FlakyRadar ranks by the **lower bound of the 95% Wilson score interval** of the flake rate:

```
p = flaky / n,  z = 1.96
lower = ( p + z²/(2n) − z · sqrt( p(1−p)/n + z²/(4n²) ) ) / ( 1 + z²/n )
```

| Test | flaky / n | Raw | Wilson lower | Rank |
|---|---|---|---|---|
| A | 2 / 10 | 20% | 5.7% | 2 |
| B | 12 / 100 | 12% | **7.0%** | **1** |

Reading: "with 95% confidence, B's true flake rate is at least 7%." It's computed in SQL (`sqrt` is built into PostgreSQL).

> SQL gotcha: `sqrt()` returns `double precision`, and `round(x, 3)` only accepts `numeric`.
> Round with `round((...)::numeric, 3)`, or round in Java.

## Implementation

- SQL: `flakyradar-api/src/main/resources/sql/test-metrics.sql` (one CTE per step above), returned by `GET /tests`,
  `/tests/{id}` and `/overview`. Classification and Wilson are computed in SQL so the list can be filtered, sorted
  and paged in the database; rates are rounded to 3 decimals only in the JSON response.
- Tests: `AnalyticsApiTest` asserts every metric and class on hand-computed fixture histories (including the worked
  example above). Mutation checks confirmed the tests catch a wrong rule order, counting local runs, and ordering
  flips by insertion instead of start time.
- Performance (`ReadPerformanceTest`, 200 tests × 400 CI runs ≈ 84,000 attempts, median of 7 after warm-up, on the
  dev laptop): metrics SQL 302 → 56 ms after [ADR-0012](adr/0012-per-test-window-index.md); slowest endpoint 93 ms;
  the limit is 300 ms.

## 5. Ground-truth validation

The suite includes **synthetic** tests (`test_case.synthetic = true`) with **known** behavior, driven by a seeded
random generator that's independent per run:

| Synthetic test | True behavior | Expected class |
|---|---|---|
| 5 tests | always pass | STABLE |
| 3 tests | fail an attempt with p = 0.15 | FLAKY |
| 1 test | fails an attempt with p = 0.40 | FLAKY |
| 1 test | always fails | BROKEN |

Implemented in `e2e-tests/.../synthetic/SyntheticFlakinessTest.java` (no browser). Each attempt's pass/fail is a
pure function of **(run seed, test name, attempt number)**, so the outcome doesn't depend on thread scheduling, and
a run can be replayed exactly with `-Dflakyradar.synthetic-seed=<seed>`. The nightly workflow uses the GitHub run id
as the seed. Over 100,000 seeds, the measured per-attempt failure rates were 0.147–0.151 for p = 0.15 and 0.401 for
p = 0.40, and two failures in a row occurred at p² (attempts are independent).

After ≥ 30 nightly runs:
- **Precision (FLAKY)** = truly flaky tests labelled FLAKY / all tests labelled FLAKY
- **Recall (FLAKY)** = truly flaky tests labelled FLAKY / all truly flaky tests

The results and the chosen thresholds are recorded in §7. Synthetic tests are excluded from every real KPI
(`includeSynthetic=false` by default).

## 6. Deferred to v2

Same-commit flake (different outcomes for the same `git_sha`), p50/p95 duration variability, impact score,
failure concentration (share of failures from the top k signatures).

## 7. Results and limitations

_To be filled in Phase 8: precision and recall, threshold tuning, before/after fix story._

Known limitations:
- With retries, an attempt failing with p = 0.15 makes the **final** result rarely fail, so flip rate is weak and
  flake rate does the work. With retries disabled, the reverse holds.
- Small n: the 10-run minimum and Wilson ranking reduce, but don't remove, noise.
- Thresholds are tuned on synthetic patterns (independent random failures). Real flakiness is often correlated
  (bad CI host, slow network), which this model doesn't capture.

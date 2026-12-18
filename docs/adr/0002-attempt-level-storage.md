# ADR-0002: Store every attempt, not just the final status

- Status: Accepted
- Date: 2026-12-18

## Context
With a retry analyzer, a test that fails then passes ends as PASSED. If only final statuses are stored, the most
common kind of flakiness (passes on retry) is invisible, and so is the CI time spent on retries.

TestNG adds a quirk: when a retry analyzer schedules a retry, TestNG reports the failed attempt as **SKIPPED**.

## Decision
Store one `test_execution` row per **attempt**, unique on `(run_id, test_case_id, attempt_number)`. The final outcome
is derived in SQL (`v_final_outcome`: highest attempt). The client records retried attempts as **FAILED**, using the
retry analyzer's own state instead of TestNG's reported status.

## Consequences
- ➕ Enables flake rate and retry cost, the project's core metrics.
- ➕ Real failure data (exception, trace) of attempts that later passed is kept for clustering.
- ➖ More rows (up to `maxRetries + 1` per test per run). Negligible at this scale (see schema.md §5).
- ➖ The client must handle the SKIPPED quirk and thread safety correctly. Covered by Phase 3 acceptance criteria.

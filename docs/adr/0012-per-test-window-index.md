# ADR-0012: Per-test window read through an index (denormalized run start time)

- Status: Accepted
- Date: 2026-12-27

## Context
Every metric looks at each test's **latest N CI runs**, ordered by the run's start time (`test_run.started_at`).
The first version of `sql/test-metrics.sql` derived the final outcome of every (test, run) pair through
`v_final_outcome`, numbered them all by recency, and kept the newest N per test.

`ReadPerformanceTest` (200 tests × 400 runs ≈ 84,000 attempts) measured that query at **302 ms**, over the 300 ms
target. `EXPLAIN ANALYZE` showed why: about 100 ms to compute 80,000 final outcomes, and a 60 ms sort that spilled to
disk, only to keep 6,000 rows. The cost grew with the total history, not with what the query returns.

The natural fix, walking each test's runs newest-first and stopping after N, needs an index ordered by the
**run's** start time. That value lived only on `test_run`, and an index can't span two tables.

## Decision
- **V2 migration:** add `test_execution.run_started_at` (a copy of `test_run.started_at`, backfilled, `NOT NULL`)
  and the index `ix_exec_case_recent (test_case_id, run_started_at DESC, run_id DESC, attempt_number DESC)
  INCLUDE (status)`.
- The metrics query uses `CROSS JOIN LATERAL` (once per test). Inside it, `DISTINCT ON` takes the first row per run
  in index order (= the highest attempt = the final outcome). The trigger filter is applied **after** that step, so
  the index order is kept, and `LIMIT :window` stops reading.
- The ingest code sets the column from the run, so the copy can never disagree with its source. Runs are immutable
  after ingest (replays are no-ops, ADR-0009).

## Consequences
- ➕ The core metrics SQL went from **302 → 56 ms**. The plan is an *Index Only Scan* that reads about 30 rows per
  test (0.06 ms each), so the cost depends on tests × window, not on months of history. The slowest endpoint is
  93 ms.
- ➕ It's a measured decision: the perf test reproduces it, and the upgrade path is covered by `MigrationTest`
  (V1 data → V2 backfill), since the hosted database already holds data.
- ➖ A denormalized column: 8 bytes per attempt, and a rule to remember (always copy from the run). It's safe because
  the source value never changes.
- ➖ Index-only scans depend on the visibility map, which autovacuum maintains. Right after a bulk load, Postgres
  falls back to a bitmap scan plus sort (still under the limit: 115 ms on the test data).
- Also resolves the ADR-0004 amendment: the analytics SQL now lives in versioned `.sql` resource files.

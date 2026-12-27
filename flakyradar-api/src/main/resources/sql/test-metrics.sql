-- Per-test flakiness metrics (docs/metrics.md). One row per test case.
--
-- Parameters:
--   :window            each test's latest N counted runs
--   :includeSynthetic  false = leave out the synthetic ground-truth tests
--   :testId            NULL = all tests, otherwise just this one
--   :minRuns, :brokenStreak, :flakeRateThreshold, :flipRateThreshold   classification rules (§3)
--
-- A "counted run" of a test (§1): a CI run (push / nightly / manual, never local) whose final attempt
-- wasn't SKIPPED. Runs are ordered by the run's start time (test_execution.run_started_at, a copy of
-- test_run.started_at: V2 migration), with the run id as a tie-breaker.

WITH windowed AS (
    -- Each test's latest :window counted runs, newest first (recency 1 = newest).
    -- LATERAL = "for each test": it walks index ix_exec_case_recent (test, run start DESC, run DESC, attempt DESC)
    -- and STOPS after :window runs, so the cost depends on tests × window, not on how much history is stored.
    SELECT t.test_case_id, w.run_id, w.started_at, w.final_status, w.attempts,
           row_number() OVER (PARTITION BY t.test_case_id ORDER BY w.started_at DESC, w.run_id DESC) AS recency
    FROM  (SELECT id AS test_case_id
           FROM   test_case
           WHERE  (:includeSynthetic OR NOT synthetic)
             AND  (CAST(:testId AS bigint) IS NULL OR id = :testId)) t
    CROSS  JOIN LATERAL (
        SELECT f.*
        FROM  (-- final outcome per run = the highest attempt = the first row per run in this index order.
               -- Only test_execution here, so it's an index-only scan of ix_exec_case_recent, already sorted.
               SELECT DISTINCT ON (e.run_started_at, e.run_id)
                      e.run_id, e.run_started_at AS started_at, e.attempt_number AS attempts, e.status AS final_status
               FROM   test_execution e
               WHERE  e.test_case_id = t.test_case_id
               ORDER  BY e.run_started_at DESC, e.run_id DESC, e.attempt_number DESC) f
        -- trigger filter AFTER picking the final attempt: same result (all attempts of a run share its trigger),
        -- but it keeps the index order, so LIMIT can stop reading early
        JOIN   test_run r ON r.id = f.run_id
        WHERE  r.trigger IN ('push', 'nightly', 'manual')
          AND  f.final_status <> 'SKIPPED'
        ORDER  BY f.started_at DESC, f.run_id DESC
        LIMIT  :window
    ) w
),
with_previous AS (
    -- the previous run's final status (in time order) for the flip rate
    SELECT w.*,
           lag(w.final_status) OVER (PARTITION BY w.test_case_id
                                     ORDER BY w.started_at, w.run_id) AS previous_status
    FROM   windowed w
),
per_test AS (
    SELECT test_case_id,
           count(*)                                                                    AS runs,
           count(*) FILTER (WHERE final_status = 'PASSED' AND attempts > 1)            AS flaky_runs,
           count(*) FILTER (WHERE final_status = 'FAILED')                             AS failed_runs,
           count(*) FILTER (WHERE previous_status IS NOT NULL
                              AND previous_status <> final_status)                     AS flips,
           count(*) FILTER (WHERE recency <= :brokenStreak AND final_status = 'FAILED') AS recent_failed_runs,
           max(started_at)                                                             AS last_run_at
    FROM   with_previous
    GROUP  BY test_case_id
),
retry_cost AS (
    -- time spent on FAILED attempts that were not the run's final attempt (i.e. attempts that got retried)
    SELECT w.test_case_id, sum(e.duration_ms) AS retry_cost_ms
    FROM   windowed w
    JOIN   test_execution e ON e.run_id = w.run_id AND e.test_case_id = w.test_case_id
    WHERE  e.status = 'FAILED'
      AND  e.attempt_number < w.attempts
    GROUP  BY w.test_case_id
),
rates AS (
    -- LEFT JOINs: a test with no counted runs still appears (runs = 0 → INSUFFICIENT_DATA)
    SELECT tc.id                                   AS test_id,
           tc.class_name,
           tc.method_name,
           tc.parameters_display,
           tc.synthetic,
           coalesce(p.runs, 0)                     AS runs,
           coalesce(p.flaky_runs, 0)               AS flaky_runs,
           coalesce(p.failed_runs, 0)              AS failed_runs,
           coalesce(p.recent_failed_runs, 0)       AS recent_failed_runs,
           CASE WHEN p.runs > 0 THEN p.flaky_runs::float8  / p.runs       ELSE 0 END AS flake_rate,
           CASE WHEN p.runs > 0 THEN p.failed_runs::float8 / p.runs       ELSE 0 END AS hard_failure_rate,
           CASE WHEN p.runs > 1 THEN p.flips::float8 / (p.runs - 1)       ELSE 0 END AS flip_rate,
           coalesce(rc.retry_cost_ms, 0)           AS retry_cost_ms,
           p.last_run_at
    FROM   test_case tc
    LEFT   JOIN per_test   p  ON p.test_case_id  = tc.id
    LEFT   JOIN retry_cost rc ON rc.test_case_id = tc.id
    WHERE  (:includeSynthetic OR NOT tc.synthetic)
      AND  (CAST(:testId AS bigint) IS NULL OR tc.id = :testId)
)
SELECT r.*,
       -- §4: lower bound of the 95% Wilson score interval of the flake rate (z = 1.96).
       -- greatest(0, …) removes floating-point dust (e.g. -1e-17) when the rate is exactly 0.
       CASE WHEN r.runs = 0 THEN 0
            ELSE greatest(0,
                   ( r.flake_rate + 1.96 ^ 2 / (2 * r.runs)
                     - 1.96 * sqrt(r.flake_rate * (1 - r.flake_rate) / r.runs + 1.96 ^ 2 / (4.0 * r.runs ^ 2)) )
                   / (1 + 1.96 ^ 2 / r.runs))
       END AS flake_rate_wilson_lower,
       -- §3: first matching rule wins; BROKEN is checked before FLAKY on purpose
       CASE WHEN r.runs < :minRuns                                  THEN 'INSUFFICIENT_DATA'
            WHEN r.recent_failed_runs >= :brokenStreak              THEN 'BROKEN'
            WHEN r.flake_rate >= :flakeRateThreshold
              OR r.flip_rate  >= :flipRateThreshold                 THEN 'FLAKY'
            ELSE                                                         'STABLE'
       END AS classification
FROM   rates r

-- One test's counted runs (the same runs its metrics use), newest first, with every attempt of each run.

WITH runs AS (
    SELECT r.id, r.run_uuid, r.started_at, r.trigger, r.git_sha, f.final_status
    FROM   v_final_outcome f
    JOIN   test_run r ON r.id = f.run_id
    WHERE  f.test_case_id = :testId
      AND  r.trigger IN ('push', 'nightly', 'manual')
      AND  f.final_status <> 'SKIPPED'
    ORDER  BY r.started_at DESC, r.id DESC
    LIMIT  :window
)
SELECT runs.run_uuid, runs.started_at, runs.trigger, runs.git_sha, runs.final_status,
       e.attempt_number, e.status, e.duration_ms, e.failure_signature_id, s.category
FROM   runs
JOIN   test_execution e         ON e.run_id = runs.id AND e.test_case_id = :testId
LEFT   JOIN failure_signature s ON s.id = e.failure_signature_id
ORDER  BY runs.started_at DESC, runs.id DESC, e.attempt_number

-- Failure signatures seen in the latest :window CI runs, broken down per test (docs/api-contract.md §3).
-- One row per (signature, test); the Java side rolls them up per signature.
-- The cluster window is GLOBAL (the latest N CI runs of the suite), unlike the per-test window of the metrics.

WITH recent_runs AS (
    SELECT id
    FROM   test_run
    WHERE  trigger IN ('push', 'nightly', 'manual')
    ORDER  BY started_at DESC, id DESC
    LIMIT  :window
)
SELECT s.id                 AS signature_id,
       s.category,
       s.exception_type,
       s.normalized_message,
       s.top_app_frame,
       tc.id                AS test_id,
       tc.class_name,
       tc.method_name,
       count(*)             AS attempts,
       max(e.started_at)    AS last_seen_at
FROM   test_execution e
JOIN   recent_runs rr       ON rr.id = e.run_id
JOIN   failure_signature s  ON s.id  = e.failure_signature_id
JOIN   test_case tc         ON tc.id = e.test_case_id
WHERE  (:includeSynthetic OR NOT tc.synthetic)
GROUP  BY s.id, tc.id

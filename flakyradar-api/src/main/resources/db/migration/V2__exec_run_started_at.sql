-- V2 (Phase 6): let the metrics query read each test's LATEST runs through an index, instead of the whole history.
--
-- The metrics need each test's latest N CI runs, ordered by the RUN's start time (test_run.started_at). With that
-- value only on test_run, PostgreSQL had to compute the final outcome of every (test, run) pair ever stored and
-- sort them all, only to keep the newest 30 per test (cost grows with history; 300 ms at 84k attempts).
--
-- Copying the run's start time onto each attempt allows an index in exactly the order the query reads:
-- per test, newest run first, highest attempt first. The query then stops after N runs per test.
-- Safe denormalization: a run's start time never changes after ingest (runs are immutable; replays are no-ops).

ALTER TABLE test_execution ADD COLUMN run_started_at timestamptz;

UPDATE test_execution e
SET    run_started_at = r.started_at
FROM   test_run r
WHERE  r.id = e.run_id;

ALTER TABLE test_execution ALTER COLUMN run_started_at SET NOT NULL;

-- INCLUDE (status): the final status is read from the index itself, without visiting the table rows
CREATE INDEX ix_exec_case_recent
    ON test_execution (test_case_id, run_started_at DESC, run_id DESC, attempt_number DESC)
    INCLUDE (status);

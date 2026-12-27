package io.github.anmolpurwar.flakyradar.api.runs;

import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Page;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Read-side SQL for runs (ADR-0004). The per-run counts use a {@code LATERAL} subquery that reads only that run's
 * attempts through the {@code UNIQUE (run_id, test_case_id, attempt_number)} index, so listing 20 runs never scans
 * the whole execution history.
 */
@Repository
public class RunQueries {

    /** Placeholder {@code %s}: the CTE that selects which runs (one, or one page). */
    private static final String SUMMARY_SQL = """
            WITH selected AS (%s)
            SELECT r.run_uuid, r.trigger, r.git_sha, r.branch, r.started_at, r.finished_at, c.*
            FROM   selected r
            CROSS  JOIN LATERAL (
                -- final outcome of each test in this run = its highest attempt (same rule as v_final_outcome)
                SELECT count(*)                                                          AS tests,
                       count(*) FILTER (WHERE final_status = 'PASSED')                   AS passed,
                       count(*) FILTER (WHERE final_status = 'FAILED')                   AS failed,
                       count(*) FILTER (WHERE final_status = 'SKIPPED')                  AS skipped,
                       count(*) FILTER (WHERE final_status = 'PASSED' AND attempts > 1)  AS flaky_passed,
                       coalesce(sum(attempts), 0)                                        AS attempts
                FROM  (SELECT DISTINCT ON (e.test_case_id) e.attempt_number AS attempts, e.status AS final_status
                       FROM   test_execution e
                       WHERE  e.run_id = r.id
                       ORDER  BY e.test_case_id, e.attempt_number DESC) f
            ) c
            ORDER  BY r.started_at DESC, r.id DESC
            """;

    private final JdbcClient jdbc;

    public RunQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<RunSummary> summary(UUID runUuid) {
        return jdbc.sql(SUMMARY_SQL.formatted("SELECT * FROM test_run WHERE run_uuid = :runUuid"))
                .param("runUuid", runUuid)
                .query(RunQueries::runSummary)
                .optional();
    }

    /** All runs (local included: this is a log, not a metric), newest first. */
    public Page<RunSummary> page(int page, int size) {
        long total = jdbc.sql("SELECT count(*) FROM test_run").query(Long.class).single();
        List<RunSummary> items = jdbc.sql(SUMMARY_SQL.formatted(
                        "SELECT * FROM test_run ORDER BY started_at DESC, id DESC LIMIT :size OFFSET :offset"))
                .param("size", size)
                .param("offset", (long) page * size)
                .query(RunQueries::runSummary)
                .list();
        return new Page<>(page, size, total, items);
    }

    private static RunSummary runSummary(ResultSet rs, int rowNum) throws SQLException {
        return new RunSummary(
                rs.getObject("run_uuid", UUID.class),
                rs.getString("trigger"),
                rs.getString("git_sha"),
                rs.getString("branch"),
                rs.getObject("started_at", OffsetDateTime.class).toInstant(),
                Optional.ofNullable(rs.getObject("finished_at", OffsetDateTime.class))
                        .map(OffsetDateTime::toInstant).orElse(null),
                rs.getLong("tests"),
                rs.getLong("passed"),
                rs.getLong("failed"),
                rs.getLong("skipped"),
                rs.getLong("flaky_passed"),
                rs.getLong("attempts"));
    }
}

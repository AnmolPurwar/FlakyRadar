package io.github.anmolpurwar.flakyradar.api.runs;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Read-side SQL (ADR-0004: native SQL for reads). Built on {@code v_final_outcome}, the view that picks each test's
 * last attempt in a run.
 */
@Repository
public class RunQueries {

    private final JdbcClient jdbc;

    public RunQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<RunSummary> summary(UUID runUuid) {
        return jdbc.sql("""
                        SELECT r.run_uuid, r.trigger, r.git_sha, r.branch, r.started_at, r.finished_at,
                               count(f.test_case_id)                                              AS tests,
                               count(*) FILTER (WHERE f.final_status = 'PASSED')                   AS passed,
                               count(*) FILTER (WHERE f.final_status = 'FAILED')                   AS failed,
                               count(*) FILTER (WHERE f.final_status = 'SKIPPED')                  AS skipped,
                               count(*) FILTER (WHERE f.final_status = 'PASSED' AND f.attempts > 1) AS flaky_passed,
                               coalesce(sum(f.attempts), 0)                                       AS attempts
                        FROM test_run r
                        LEFT JOIN v_final_outcome f ON f.run_id = r.id
                        WHERE r.run_uuid = :runUuid
                        GROUP BY r.id
                        """)
                .param("runUuid", runUuid)
                .query((rs, row) -> new RunSummary(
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
                        rs.getLong("attempts")))
                .optional();
    }
}

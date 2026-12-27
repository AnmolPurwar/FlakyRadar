package io.github.anmolpurwar.flakyradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Phase 6 criterion: every read endpoint answers in under 300 ms on 30+ days of data.
 *
 * <p>Dataset: 200 tests × 400 CI runs (100 days at 4 runs a day) ≈ 84,000 attempts, 5% of first attempts fail and
 * are retried. That's far more than the real suite will accumulate for a long time.
 *
 * <p>Timing in tests can itself be flaky, so the measurement is made robust: 3 warm-up calls (JIT, plan caching),
 * then the MEDIAN of 7, which ignores one-off pauses. The limit is the product requirement (300 ms), not a tight
 * benchmark, so normal CI noise doesn't fail it.
 */
class ReadPerformanceTest extends ApiIntegrationTest {

    private static final long LIMIT_MS = 300;

    @Test
    void readEndpointsStayUnder300msOnAHundredDaysOfHistory() {
        loadHistory();
        long testId = jdbc.sql("SELECT min(id) FROM test_case").query(Long.class).single();
        String runUuid = jdbc.sql("SELECT run_uuid::text FROM test_run ORDER BY started_at DESC LIMIT 1")
                .query(String.class).single();

        List<String> paths = List.of(
                "/api/v1/overview",
                "/api/v1/tests",
                "/api/v1/tests?classification=FLAKY&sort=retryCost",
                "/api/v1/tests/" + testId,
                "/api/v1/tests/" + testId + "?window=200",
                "/api/v1/failures/clusters",
                "/api/v1/runs",
                "/api/v1/runs/" + runUuid);

        Map<String, Long> medians = new LinkedHashMap<>();
        for (String path : paths) {
            medians.put(path, medianMillis(path));
        }

        System.out.println("[perf] " + jdbc.sql("SELECT count(*) FROM test_execution").query(Long.class).single()
                + " attempts, " + jdbc.sql("SELECT count(*) FROM test_run").query(Long.class).single() + " runs");
        medians.forEach((path, ms) -> System.out.printf("[perf] %4d ms  %s%n", ms, path));
        System.out.println("[perf] metrics SQL: " + explainAnalyze());

        assertThat(medians).allSatisfy((path, ms) -> assertThat(ms).as(path).isLessThan(LIMIT_MS));
    }

    private void loadHistory() {
        jdbc.sql("""
                INSERT INTO failure_signature (fingerprint, exception_type, normalized_message, category)
                SELECT encode(sha256(convert_to('sig' || g, 'UTF8')), 'hex'), 'org.openqa.selenium.TimeoutException',
                       'perf signature ' || g, 'TIMEOUT'
                FROM generate_series(1, 20) g""").update();
        jdbc.sql("""
                INSERT INTO test_case (class_name, method_name)
                SELECT 'perf.Class' || (g % 20), 'test' || g FROM generate_series(1, 200) g""").update();
        jdbc.sql("""
                INSERT INTO test_run (run_uuid, request_hash, trigger, started_at)
                SELECT gen_random_uuid(), repeat('0', 64), CASE WHEN g % 4 = 0 THEN 'nightly' ELSE 'push' END,
                       timestamptz '2026-08-01 00:00Z' + g * interval '6 hours'
                FROM generate_series(1, 400) g""").update();
        jdbc.sql("""
                INSERT INTO test_execution (run_id, test_case_id, attempt_number, status, started_at, duration_ms,
                                            run_started_at)
                SELECT r.id, tc.id, 1, CASE WHEN random() < 0.05 THEN 'FAILED' ELSE 'PASSED' END, r.started_at,
                       (random() * 5000)::int, r.started_at
                FROM test_run r CROSS JOIN test_case tc""").update();
        jdbc.sql("UPDATE test_execution SET failure_signature_id = 1 + test_case_id % 20 WHERE status = 'FAILED'")
                .update();
        jdbc.sql("""
                INSERT INTO test_execution (run_id, test_case_id, attempt_number, status, started_at, duration_ms,
                                            run_started_at)
                SELECT run_id, test_case_id, 2, 'PASSED', started_at, 2000, run_started_at
                FROM test_execution WHERE status = 'FAILED'""").update();
        // Fresh statistics and visibility map, as autovacuum maintains them in production (index-only scans need it)
        jdbc.sql("VACUUM ANALYZE").update();
    }

    private long medianMillis(String path) {
        for (int i = 0; i < 3; i++) {
            assertThat(get(path).statusCode()).as(path).isEqualTo(200);
        }
        long[] samples = new long[7];
        for (int i = 0; i < samples.length; i++) {
            long start = System.nanoTime();
            HttpResponse<String> response = get(path);
            samples[i] = (System.nanoTime() - start) / 1_000_000;
            assertThat(response.statusCode()).isEqualTo(200);
        }
        Arrays.sort(samples);
        return samples[samples.length / 2];
    }

    /** Execution time of the core metrics query for all tests, as reported by PostgreSQL itself. */
    private String explainAnalyze() {
        String sql = new String(readSql("sql/test-metrics.sql"))
                .replace(":window", "30").replace(":includeSynthetic", "false")
                .replace("CAST(:testId AS bigint)", "CAST(NULL AS bigint)").replace(":testId", "NULL")
                .replace(":minRuns", "10").replace(":brokenStreak", "5")
                .replace(":flakeRateThreshold", "0.05").replace(":flipRateThreshold", "0.10");
        List<String> plan = new ArrayList<>(jdbc.sql("EXPLAIN (ANALYZE, BUFFERS) " + sql).query(String.class).list());
        if (Boolean.getBoolean("perf.plan")) {
            plan.forEach(line -> System.out.println("[plan] " + line));
        }
        return plan.getLast().trim();
    }

    private static byte[] readSql(String path) {
        try (var in = ReadPerformanceTest.class.getClassLoader().getResourceAsStream(path)) {
            return in.readAllBytes();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}

package io.github.anmolpurwar.flakyradar.api;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Writes test histories straight into the database, in the notation of docs/metrics.md:
 * one string per run, one letter per attempt. {@code "P"} passed first time, {@code "FP"} failed then passed on
 * retry, {@code "FFF"} failed all three attempts, {@code "S"} skipped.
 *
 * <p>Inserting rows directly (rather than POSTing) gives exact control over run times and triggers, so the
 * analytics tests can set up long histories quickly and precisely. Ingest itself is covered by IngestApiTest.
 *
 * <p>Durations are fixed so retry cost is easy to compute by hand: PASSED 500 ms, FAILED 1000 ms, SKIPPED 0 ms.
 */
final class HistoryFixture {

    static final int FAILED_MS = 1000;

    private final JdbcClient jdbc;
    private Instant clock = Instant.parse("2026-11-01T00:00:00Z");

    HistoryFixture(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    long testCase(String methodName) {
        return testCase(methodName, false);
    }

    long testCase(String methodName, boolean synthetic) {
        return jdbc.sql("""
                        INSERT INTO test_case (class_name, method_name, synthetic)
                        VALUES ('io.github.anmolpurwar.flakyradar.e2e.FixtureTest', :method, :synthetic) RETURNING id""")
                .param("method", methodName)
                .param("synthetic", synthetic)
                .query(Long.class).single();
    }

    long signature(String name, String category) {
        return jdbc.sql("""
                        INSERT INTO failure_signature (fingerprint, exception_type, normalized_message, category)
                        VALUES (encode(sha256(convert_to(:name, 'UTF8')), 'hex'), 'org.openqa.selenium.TimeoutException',
                                :name, :category) RETURNING id""")
                .param("name", name)
                .param("category", category)
                .query(Long.class).single();
    }

    /** One new run per pattern, each an hour after the previous one (oldest first). */
    void runs(long testId, String trigger, String... patterns) {
        for (String pattern : patterns) {
            attempts(run(trigger, next()), testId, pattern, null);
        }
    }

    /** Like {@link #runs} but every FAILED attempt carries the given failure signature. */
    void runsWithSignature(long testId, long signatureId, String... patterns) {
        for (String pattern : patterns) {
            attempts(run("nightly", next()), testId, pattern, signatureId);
        }
    }

    /** {@code count} copies of {@code pattern}. */
    static String[] times(int count, String pattern) {
        String[] patterns = new String[count];
        java.util.Arrays.fill(patterns, pattern);
        return patterns;
    }

    long run(String trigger, Instant startedAt) {
        return jdbc.sql("""
                        INSERT INTO test_run (run_uuid, request_hash, trigger, started_at)
                        VALUES (:uuid, repeat('0', 64), :trigger, :startedAt) RETURNING id""")
                .param("uuid", UUID.randomUUID())
                .param("trigger", trigger)
                .param("startedAt", startedAt.atOffset(ZoneOffset.UTC))
                .query(Long.class).single();
    }

    void attempts(long runId, long testId, String pattern, Long signatureId) {
        for (int i = 0; i < pattern.length(); i++) {
            String status = switch (pattern.charAt(i)) {
                case 'P' -> "PASSED";
                case 'F' -> "FAILED";
                case 'S' -> "SKIPPED";
                default -> throw new IllegalArgumentException("unknown attempt letter in " + pattern);
            };
            jdbc.sql("""
                            INSERT INTO test_execution (run_id, test_case_id, attempt_number, status, started_at,
                                                        duration_ms, failure_signature_id, run_started_at)
                            SELECT :run, :test, :attempt, :status, started_at, :duration, :signature, started_at
                            FROM test_run WHERE id = :run""")
                    .param("run", runId)
                    .param("test", testId)
                    .param("attempt", i + 1)
                    .param("status", status)
                    .param("duration", switch (status) {
                        case "PASSED" -> 500;
                        case "FAILED" -> FAILED_MS;
                        default -> 0;
                    })
                    .param("signature", "FAILED".equals(status) ? signatureId : null, java.sql.Types.BIGINT)
                    .update();
        }
    }

    Instant next() {
        clock = clock.plus(Duration.ofHours(1));
        return clock;
    }
}

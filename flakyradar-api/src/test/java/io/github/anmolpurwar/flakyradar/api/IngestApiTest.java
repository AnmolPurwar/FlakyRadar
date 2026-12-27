package io.github.anmolpurwar.flakyradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Phase 4 acceptance criteria for {@code POST /api/v1/runs} (docs/roadmap.md). */
class IngestApiTest extends ApiIntegrationTest {

    // --- Fixture → exact row counts ------------------------------------------------------------------------

    @Test
    void contractExampleIsStoredWithExactRowCounts() {
        UUID runUuid = UUID.randomUUID();

        HttpResponse<String> response = postRun(RunJson.contractExample(runUuid));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.headers().firstValue("Location")).hasValue("/api/v1/runs/" + runUuid);
        assertThat(response.body()).contains("\"executionsStored\":2").contains(runUuid.toString())
                .doesNotContain("created");

        assertThat(count("test_run")).isEqualTo(1);
        assertThat(count("test_case")).isEqualTo(1);        // two attempts, ONE test
        assertThat(count("test_execution")).isEqualTo(2);
        assertThat(count("failure_signature")).isEqualTo(1); // only the FAILED attempt

        Map<String, Object> failed = jdbc.sql("""
                        SELECT e.status, e.failure_signature_id, s.category, s.normalized_message, s.top_app_frame
                        FROM test_execution e JOIN failure_signature s ON s.id = e.failure_signature_id
                        WHERE e.attempt_number = 1""").query().singleRow();
        assertThat(failed.get("category")).isEqualTo("TIMEOUT");
        assertThat(failed.get("top_app_frame")).isEqualTo("io.github.anmolpurwar.flakyradar.e2e.pages.CheckoutPage.finish");
        assertThat((String) failed.get("normalized_message")).contains("tried for <N> second(s)");

        assertThat(jdbc.sql("SELECT failure_signature_id IS NULL FROM test_execution WHERE attempt_number = 2")
                .query(Boolean.class).single()).as("PASSED attempt has no signature").isTrue();
        assertThat(jdbc.sql("SELECT final_status FROM v_final_outcome").query(String.class).single()).isEqualTo("PASSED");
    }

    // --- Idempotency ---------------------------------------------------------------------------------------

    @Test
    void replayOfTheSameBodyReturns200AndStoresNothingNew() {
        String body = RunJson.contractExample(UUID.randomUUID());
        HttpResponse<String> first = postRun(body);

        HttpResponse<String> replay = postRun(body);

        assertThat(replay.statusCode()).isEqualTo(200);
        assertThat(replay.body()).isEqualTo(first.body());
        assertThat(count("test_run")).isEqualTo(1);
        assertThat(count("test_execution")).isEqualTo(2);
    }

    @Test
    void sameRunUuidWithADifferentBodyIs409() {
        UUID runUuid = UUID.randomUUID();
        postRun(RunJson.contractExample(runUuid));

        HttpResponse<String> conflict = postRun(RunJson.run(runUuid, RunJson.passed("somethingElse", 1)));

        assertThat(conflict.statusCode()).isEqualTo(409);
        assertThat(conflict.headers().firstValue("Content-Type")).hasValueSatisfying(
                ct -> assertThat(ct).startsWith("application/problem+json"));
        assertThat(count("test_execution")).isEqualTo(2); // original data untouched
    }

    @Test
    void concurrentIdenticalPostsStoreTheRunExactlyOnce() throws Exception {
        byte[] body = RunJson.contractExample(UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);
        List<Callable<Integer>> posts = IntStream.range(0, 8)
                .<Callable<Integer>>mapToObj(i -> () -> postRun(body, API_KEY).statusCode()).toList();

        List<Integer> statuses;
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            statuses = pool.invokeAll(posts).stream().map(IngestApiTest::join).toList();
        }

        assertThat(statuses).containsOnly(200, 201);
        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(count("test_run")).isEqualTo(1);
        assertThat(count("test_execution")).isEqualTo(2);
    }

    @Test
    void minimalPayloadWithOnlyRequiredFieldsIsAccepted() {
        HttpResponse<String> response = postRun("""
                {"runUuid":"%s","trigger":"manual","startedAt":"2026-12-27T00:00:00Z",
                 "executions":[{"className":"Smoke","methodName":"image","attemptNumber":1,"status":"PASSED",
                                "startedAt":"2026-12-27T00:00:00Z","durationMs":1}]}""".formatted(UUID.randomUUID()));

        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        assertThat(jdbc.sql("SELECT synthetic FROM test_case").query(Boolean.class).single()).isFalse();
    }

    // --- Auth ------------------------------------------------------------------------------------------------

    @Test
    void missingOrWrongApiKeyIs401AndStoresNothing() {
        byte[] body = RunJson.contractExample(UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);

        assertThat(postRun(body, null).statusCode()).isEqualTo(401);
        assertThat(postRun(body, "wrong-key").statusCode()).isEqualTo(401);
        assertThat(count("test_run")).isZero();
    }

    @Test
    void readEndpointsNeedNoApiKey() {
        assertThat(get("/api/v1/runs/" + UUID.randomUUID()).statusCode()).isEqualTo(404); // 404, not 401
        assertThat(get("/actuator/health").statusCode()).isEqualTo(200);
    }

    // --- Validation ------------------------------------------------------------------------------------------

    @Test
    void invalidPayloadIs400ListingEveryProblem() {
        String body = RunJson.run(UUID.randomUUID(),
                        RunJson.passed("a", 0),                       // attemptNumber must be >= 1
                        RunJson.failed("b", 1, "x").replace(
                                "\"exceptionType\":\"org.openqa.selenium.TimeoutException\",", "")) // FAILED needs exceptionType
                .replace("\"trigger\":\"nightly\"", "\"trigger\":\"weekly\"");             // not an allowed trigger

        HttpResponse<String> response = postRun(body);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                ct -> assertThat(ct).startsWith("application/problem+json"));
        assertThat(response.body())
                .contains("\"title\":\"Invalid run payload\"")
                .contains("\"field\":\"trigger\"")
                .contains("\"field\":\"executions[0].attemptNumber\"")
                .contains("\"field\":\"executions[1].exceptionType\"");
        assertThat(count("test_run")).isZero();
    }

    @Test
    void malformedJsonIs400() {
        HttpResponse<String> response = postRun("{\"runUuid\": ");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("\"field\":\"body\"");
    }

    @Test
    void duplicateAttemptInOneBatchIs400() {
        HttpResponse<String> response = postRun(RunJson.run(UUID.randomUUID(),
                RunJson.passed("a", 1), RunJson.passed("a", 1)));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("duplicate attempt");
    }

    @Test
    void oversizedBodyIs413() {
        byte[] huge = new byte[5 * 1024 * 1024 + 1];

        assertThat(postRun(huge, API_KEY).statusCode()).isEqualTo(413);
    }

    // --- Server-side processing -----------------------------------------------------------------------------

    @Test
    void longStackTraceIsTruncatedTo8KbAndFlagged() {
        String longTrace = RunJson.trace().repeat(400); // ~40 KB
        postRun(RunJson.run(UUID.randomUUID(), RunJson.failed("a", 1, "boom", longTrace)));

        Map<String, Object> row = jdbc.sql("SELECT octet_length(stack_trace) AS bytes, stack_trace_truncated FROM test_execution")
                .query().singleRow();
        assertThat(((Number) row.get("bytes")).intValue()).isBetween(7000, 8192);
        assertThat(row.get("stack_trace_truncated")).isEqualTo(true);
    }

    @Test
    void sameFailureAcrossRunsSharesOneSignature() {
        postRun(RunJson.run(UUID.randomUUID(), RunJson.failed("a", 1,
                "waiting for visibility of By.id: finish (tried for 10 second(s)) session 3f2a9c0e1b7d4e6f")));
        postRun(RunJson.run(UUID.randomUUID(), RunJson.failed("a", 1,
                "waiting for visibility of By.id: finish (tried for 15 second(s)) session 99aa00bb11cc22dd")));

        assertThat(count("test_run")).isEqualTo(2);
        assertThat(count("failure_signature")).isEqualTo(1);
        assertThat(count("test_case")).isEqualTo(1);
    }

    @Test
    void dataProviderParametersMakeSeparateTestCases() {
        String user1 = RunJson.passed("login", 1).replace("\"parameters\":[]", "\"parameters\":[\"standard_user\"]");
        String user2 = RunJson.passed("login", 1).replace("\"parameters\":[]", "\"parameters\":[\"problem_user\"]");

        postRun(RunJson.run(UUID.randomUUID(), user1, user2));

        assertThat(jdbc.sql("SELECT parameters_display FROM test_case ORDER BY 1").query(String.class).list())
                .containsExactly("[problem_user]", "[standard_user]");
    }

    // --- Read side -------------------------------------------------------------------------------------------

    @Test
    void runSummaryCountsFinalOutcomes() {
        UUID runUuid = UUID.randomUUID();
        postRun(RunJson.run(runUuid,
                RunJson.failed("flaky", 1, "x"), RunJson.passed("flaky", 2),   // flaky: passed on retry
                RunJson.passed("stable", 1),
                RunJson.failed("broken", 1, "x"), RunJson.failed("broken", 2, "x"), RunJson.failed("broken", 3, "x")));

        HttpResponse<String> response = get("/api/v1/runs/" + runUuid);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .contains("\"tests\":3", "\"passed\":2", "\"failed\":1", "\"skipped\":0",
                        "\"flakyPassed\":1", "\"attempts\":6", "\"trigger\":\"nightly\"");
    }

    private static Integer join(Future<Integer> future) {
        try {
            return future.get();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}

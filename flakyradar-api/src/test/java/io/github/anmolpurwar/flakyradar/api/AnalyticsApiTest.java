package io.github.anmolpurwar.flakyradar.api;

import static io.github.anmolpurwar.flakyradar.api.HistoryFixture.FAILED_MS;
import static io.github.anmolpurwar.flakyradar.api.HistoryFixture.times;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Phase 6 acceptance criteria (docs/roadmap.md): every metric and every class asserted EXACTLY on fixture histories
 * whose values are computed by hand in the comments (definitions: docs/metrics.md).
 * Default rules: window 30, min 10 runs, BROKEN = latest 5 FAILED, FLAKY = flake ≥ 0.05 or flip ≥ 0.10.
 */
class AnalyticsApiTest extends ApiIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    HistoryFixture fixture;

    @BeforeEach
    void fixture() {
        fixture = new HistoryFixture(jdbc);
    }

    @Nested
    class Metrics {

        @Test
        void workedExampleFromMetricsDoc() {
            // metrics.md §2, oldest → newest
            long id = fixture.testCase("completeOrder");
            fixture.runs(id, "nightly", "P", "FP", "P", "P", "FFF", "P", "P", "FP", "P", "P");

            JsonNode detail = getJson("/api/v1/tests/" + id);
            JsonNode test = detail.get("test");

            assertThat(test.get("runs").asLong()).isEqualTo(10);
            assertThat(test.get("flakeRate").asDouble()).isEqualTo(0.2);          // runs 2 and 8: 2 / 10
            assertThat(test.get("hardFailureRate").asDouble()).isEqualTo(0.1);    // run 5: 1 / 10
            assertThat(test.get("flipRate").asDouble()).isEqualTo(0.222);         // 4→5 and 5→6: 2 / 9
            assertThat(test.get("retryCostMs").asLong()).isEqualTo(4 * FAILED_MS); // 1 (run 2) + 2 (run 5) + 1 (run 8)
            assertThat(test.get("flakeRateWilsonLower").asDouble()).isEqualTo(0.057); // metrics.md §4: 2 / 10
            assertThat(test.get("classification").asString()).isEqualTo("FLAKY");
            assertThat(test.get("lastRunAt").asString()).isNotBlank();

            // History: the same 10 runs, newest first, with every attempt
            JsonNode history = detail.get("history");
            assertThat(history).hasSize(10);
            assertThat(history.get(0).get("finalStatus").asString()).isEqualTo("PASSED");
            JsonNode run5 = history.get(5);
            assertThat(run5.get("finalStatus").asString()).isEqualTo("FAILED");
            assertThat(statuses(run5.get("attempts"))).containsExactly("FAILED", "FAILED", "FAILED");
            assertThat(statuses(history.get(2).get("attempts"))).containsExactly("FAILED", "PASSED"); // run 8
        }

        @Test
        void neverFailingTestIsStableWithZeroMetrics() {
            long id = fixture.testCase("login");
            fixture.runs(id, "push", times(12, "P"));

            JsonNode test = getJson("/api/v1/tests/" + id).get("test");

            assertThat(test.get("classification").asString()).isEqualTo("STABLE");
            assertThat(test.get("runs").asLong()).isEqualTo(12);
            assertThat(test.get("flakeRate").asDouble()).isZero();
            assertThat(test.get("flakeRateWilsonLower").asDouble()).isZero(); // no floating-point dust below 0
            assertThat(test.get("flipRate").asDouble()).isZero();
            assertThat(test.get("retryCostMs").asLong()).isZero();
        }

        @Test
        void flipsAloneMakeATestFlakyWhenRetriesAreOff() {
            // single attempts: no flake ever visible, but the outcome changes P→F→P: 2 flips / 9 = 0.222
            long id = fixture.testCase("sortByPrice");
            fixture.runs(id, "push", "P", "P", "P", "F", "P", "P", "P", "P", "P", "P");

            JsonNode test = getJson("/api/v1/tests/" + id).get("test");

            assertThat(test.get("flakeRate").asDouble()).isZero();
            assertThat(test.get("flipRate").asDouble()).isEqualTo(0.222);
            assertThat(test.get("hardFailureRate").asDouble()).isEqualTo(0.1);
            assertThat(test.get("retryCostMs").asLong()).isZero(); // a single failed attempt is final: nothing retried
            assertThat(test.get("classification").asString()).isEqualTo("FLAKY");
        }

        @Test
        void flipOrderFollowsRunStartTimeNotInsertOrder() {
            // inserted alternating P, F, P, F … but by start time it's FFFFF then PPPPP: exactly 1 flip / 9
            long id = fixture.testCase("checkout");
            Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
            for (int i = 0; i < 5; i++) {
                fixture.attempts(fixture.run("nightly", t0.plusSeconds(3600L * (5 + i))), id, "P", null);
                fixture.attempts(fixture.run("nightly", t0.plusSeconds(3600L * i)), id, "F", null);
            }

            JsonNode test = getJson("/api/v1/tests/" + id).get("test");

            assertThat(test.get("flipRate").asDouble()).isEqualTo(0.111);
        }

        @Test
        void windowKeepsOnlyTheLatestRuns() {
            // 10 old flaky runs, then 30 clean ones: the default window (30) sees only the clean ones
            long id = fixture.testCase("addToCart");
            fixture.runs(id, "nightly", times(10, "FP"));
            fixture.runs(id, "nightly", times(30, "P"));

            JsonNode last30 = getJson("/api/v1/tests/" + id).get("test");
            JsonNode last40 = getJson("/api/v1/tests/" + id + "?window=40").get("test");

            assertThat(last30.get("runs").asLong()).isEqualTo(30);
            assertThat(last30.get("flakeRate").asDouble()).isZero();
            assertThat(last30.get("classification").asString()).isEqualTo("STABLE");
            assertThat(last40.get("runs").asLong()).isEqualTo(40);
            assertThat(last40.get("flakeRate").asDouble()).isEqualTo(0.25);          // 10 / 40
            assertThat(last40.get("retryCostMs").asLong()).isEqualTo(10 * FAILED_MS);
            assertThat(last40.get("classification").asString()).isEqualTo("FLAKY");
            assertThat(getJson("/api/v1/tests/" + id + "?window=40").get("history")).hasSize(40);
        }
    }

    @Nested
    class Classification {

        @Test
        void fewerThanTenRunsIsInsufficientDataEvenIfFlaky() {
            long id = fixture.testCase("nine");
            fixture.runs(id, "nightly", "FP", "P", "P", "P", "P", "P", "P", "P", "P");

            JsonNode test = getJson("/api/v1/tests/" + id).get("test");

            assertThat(test.get("runs").asLong()).isEqualTo(9);
            assertThat(test.get("flakeRate").asDouble()).isEqualTo(0.111); // still reported: 1 / 9
            assertThat(test.get("classification").asString()).isEqualTo("INSUFFICIENT_DATA");
        }

        @Test
        void latestFiveFailedIsBrokenEvenThoughItIsAlsoFlaky() {
            // flake rate 2/10 = 0.2 would make it FLAKY, but BROKEN is checked first (metrics.md §3)
            long id = fixture.testCase("regressed");
            fixture.runs(id, "nightly", "P", "FP", "P", "FP", "P");
            fixture.runs(id, "nightly", times(5, "FFF"));

            JsonNode test = getJson("/api/v1/tests/" + id).get("test");

            assertThat(test.get("flakeRate").asDouble()).isEqualTo(0.2);
            assertThat(test.get("hardFailureRate").asDouble()).isEqualTo(0.5);
            assertThat(test.get("classification").asString()).isEqualTo("BROKEN");
        }

        @Test
        void fourFailuresInARowAreNotYetBroken() {
            // P×6 then F×4: one flip / 9 = 0.111 → FLAKY, not BROKEN
            long id = fixture.testCase("almostBroken");
            fixture.runs(id, "nightly", times(6, "P"));
            fixture.runs(id, "nightly", times(4, "FFF"));

            JsonNode test = getJson("/api/v1/tests/" + id).get("test");

            assertThat(test.get("hardFailureRate").asDouble()).isEqualTo(0.4);
            assertThat(test.get("retryCostMs").asLong()).isEqualTo(4 * 2 * FAILED_MS); // attempts 1-2 of each run
            assertThat(test.get("classification").asString()).isEqualTo("FLAKY");
        }

        @Test
        void skippedRunsAreLeftOut() {
            // 10 passes with 3 skipped runs in between: n = 10, and the skips don't count as flips
            long id = fixture.testCase("dependsOnLogin");
            fixture.runs(id, "nightly", "P", "P", "S", "P", "P", "S", "P", "P", "P", "S", "P", "P", "P");
            long onlySkipped = fixture.testCase("alwaysSkipped");
            fixture.runs(onlySkipped, "nightly", times(12, "S"));

            JsonNode test = getJson("/api/v1/tests/" + id).get("test");
            JsonNode skipped = getJson("/api/v1/tests/" + onlySkipped).get("test");

            assertThat(test.get("runs").asLong()).isEqualTo(10);
            assertThat(test.get("flipRate").asDouble()).isZero();
            assertThat(test.get("classification").asString()).isEqualTo("STABLE");
            assertThat(skipped.get("runs").asLong()).isZero();
            assertThat(skipped.get("flakeRate").asDouble()).isZero(); // no division by zero
            assertThat(skipped.get("classification").asString()).isEqualTo("INSUFFICIENT_DATA");
            assertThat(skipped.get("lastRunAt").isNull()).isTrue();
        }

        @Test
        void localRunsAreLeftOut() {
            // a developer's flaky local runs must not count: only CI runs (push / nightly / manual) do
            long id = fixture.testCase("devLoop");
            fixture.runs(id, "local", times(12, "FP"));
            fixture.runs(id, "manual", times(10, "P"));

            JsonNode test = getJson("/api/v1/tests/" + id).get("test");

            assertThat(test.get("runs").asLong()).isEqualTo(10);
            assertThat(test.get("flakeRate").asDouble()).isZero();
            assertThat(test.get("classification").asString()).isEqualTo("STABLE");
        }
    }

    @Nested
    class TestList {

        @Test
        void rankedByWilsonLowerBoundNotRawRate() {
            // metrics.md §4: A = 2/10 (raw 20%, lower 5.7%), B = 12/100 (raw 12%, lower 7.0%) → B ranks first
            long a = fixture.testCase("smallSample");
            List<String> aRuns = new ArrayList<>(List.of(times(8, "P")));
            aRuns.addAll(List.of("FP", "FP"));
            fixture.runs(a, "nightly", aRuns.toArray(String[]::new));
            long b = fixture.testCase("largeSample");
            List<String> bRuns = new ArrayList<>(List.of(times(88, "P")));
            bRuns.addAll(List.of(times(12, "FP")));
            java.util.Collections.shuffle(bRuns, new java.util.Random(1));
            fixture.runs(b, "nightly", bRuns.toArray(String[]::new));

            JsonNode byWilson = getJson("/api/v1/tests?window=100");
            JsonNode byRawRate = getJson("/api/v1/tests?window=100&sort=flakeRate");

            assertThat(methods(byWilson)).containsExactly("largeSample", "smallSample");
            assertThat(byWilson.get("items").get(0).get("flakeRateWilsonLower").asDouble()).isEqualTo(0.070);
            assertThat(byWilson.get("items").get(1).get("flakeRateWilsonLower").asDouble()).isEqualTo(0.057);
            assertThat(methods(byRawRate)).containsExactly("smallSample", "largeSample");
        }

        @Test
        void filterByClassificationAndPage() {
            for (String name : List.of("s1", "s2", "s3")) {
                fixture.runs(fixture.testCase(name), "nightly", times(10, "P"));
            }
            for (String name : List.of("f1", "f2")) {
                fixture.runs(fixture.testCase(name), "nightly", "FP", "P", "P", "P", "P", "P", "P", "P", "P", "P");
            }

            JsonNode flaky = getJson("/api/v1/tests?classification=FLAKY&sort=name");
            JsonNode secondPage = getJson("/api/v1/tests?sort=name&size=2&page=1");

            assertThat(flaky.get("totalElements").asLong()).isEqualTo(2);
            assertThat(methods(flaky)).containsExactly("f1", "f2");
            assertThat(secondPage.get("totalElements").asLong()).isEqualTo(5);
            assertThat(methods(secondPage)).containsExactly("s1", "s2"); // sorted: f1 f2 | s1 s2 | s3

            JsonNode pastTheEnd = getJson("/api/v1/tests?size=2&page=9");
            assertThat(pastTheEnd.get("items")).isEmpty();
            assertThat(pastTheEnd.get("totalElements").asLong()).isEqualTo(5); // total still known past the last page
        }

        @Test
        void syntheticTestsAreHiddenUnlessAskedFor() {
            fixture.runs(fixture.testCase("real"), "nightly", times(10, "P"));
            long synthetic = fixture.testCase("flakyP40", true);
            fixture.runs(synthetic, "nightly", times(10, "FP"));

            assertThat(methods(getJson("/api/v1/tests"))).containsExactly("real");
            assertThat(methods(getJson("/api/v1/tests?includeSynthetic=true"))).containsExactly("flakyP40", "real");
            assertThat(getJson("/api/v1/tests/" + synthetic).get("test").get("synthetic").asBoolean()).isTrue();
        }
    }

    @Nested
    class FailuresAndOverview {

        @Test
        void clustersGroupFailuresBySignature() {
            long timeout = fixture.signature("waiting for visibility of by.id: <STR>", "TIMEOUT");
            long stale = fixture.signature("stale element reference", "STALE_ELEMENT");
            long checkout = fixture.testCase("checkout");
            long cart = fixture.testCase("cart");
            fixture.runsWithSignature(checkout, timeout, "FP", "FFP");   // 3 timeout attempts
            fixture.runsWithSignature(cart, timeout, "FP");              // 1 timeout attempt
            fixture.runsWithSignature(cart, stale, "FP");                // 1 stale attempt
            fixture.runsWithSignature(fixture.testCase("synth", true), timeout, "FFF"); // synthetic: ignored

            JsonNode clusters = getJson("/api/v1/failures/clusters");

            assertThat(clusters).hasSize(2);
            JsonNode top = clusters.get(0);
            assertThat(top.get("category").asString()).isEqualTo("TIMEOUT");
            assertThat(top.get("attempts").asLong()).isEqualTo(4);
            assertThat(top.get("testsAffected").asLong()).isEqualTo(2);
            assertThat(top.get("tests").get(0).get("methodName").asString()).isEqualTo("checkout"); // most attempts first
            assertThat(top.get("tests").get(0).get("attempts").asLong()).isEqualTo(3);
            assertThat(clusters.get(1).get("category").asString()).isEqualTo("STALE_ELEMENT");
            assertThat(getJson("/api/v1/failures/clusters?includeSynthetic=true").get(0).get("attempts").asLong())
                    .isEqualTo(7);
        }

        @Test
        void overviewSumsNonSyntheticTests() {
            long timeout = fixture.signature("timeout", "TIMEOUT");
            fixture.runs(fixture.testCase("stable"), "nightly", times(10, "P"));
            long flaky = fixture.testCase("flaky");
            fixture.runsWithSignature(flaky, timeout, "FP", "FP", "P", "P", "P", "P", "P", "P", "P", "P");
            fixture.runs(fixture.testCase("broken"), "nightly", times(10, "FFF"));
            fixture.runs(fixture.testCase("new"), "nightly", "P");
            fixture.runs(fixture.testCase("synth", true), "nightly", times(10, "FP"));

            JsonNode overview = getJson("/api/v1/overview");

            assertThat(overview.get("window").asInt()).isEqualTo(30);
            assertThat(overview.get("runsInWindow").asLong()).isEqualTo(30); // 41 CI runs exist; the latest 30
            JsonNode tests = overview.get("tests");
            assertThat(tests.get("total").asLong()).isEqualTo(4);
            assertThat(tests.get("stable").asLong()).isEqualTo(1);
            assertThat(tests.get("flaky").asLong()).isEqualTo(1);
            assertThat(tests.get("broken").asLong()).isEqualTo(1);
            assertThat(tests.get("insufficientData").asLong()).isEqualTo(1);
            // flaky runs / runs over real tests: 2 / (10 + 10 + 10 + 1) = 0.0645…
            assertThat(overview.get("overallFlakeRate").asDouble()).isEqualTo(0.065);
            // retried failures: flaky 2 × 1 attempt + broken 10 × 2 attempts (synthetic excluded)
            assertThat(overview.get("retryCostMs").asLong()).isEqualTo(22L * FAILED_MS);
            assertThat(overview.get("topClusters")).hasSize(1);
        }
    }

    @Nested
    class Requests {

        @Test
        void unknownTestIs404() {
            assertThat(get("/api/v1/tests/999999").statusCode()).isEqualTo(404);
        }

        @Test
        void invalidParametersAre400ProblemJson() {
            for (String path : List.of("/api/v1/tests?window=1", "/api/v1/tests?window=201",
                    "/api/v1/tests?classification=WOBBLY", "/api/v1/tests?sort=random", "/api/v1/tests?size=500",
                    "/api/v1/runs?page=-1", "/api/v1/overview?window=0")) {
                HttpResponse<String> response = get(path);
                assertThat(response.statusCode()).as(path).isEqualTo(400);
                assertThat(response.headers().firstValue("Content-Type")).as(path)
                        .hasValueSatisfying(ct -> assertThat(ct).startsWith("application/problem+json"));
            }
        }

        @Test
        void runListIsPagedNewestFirst() {
            long id = fixture.testCase("t");
            fixture.runs(id, "nightly", "P", "FP", "FFF");

            JsonNode page = getJson("/api/v1/runs?size=2");

            assertThat(page.get("totalElements").asLong()).isEqualTo(3);
            assertThat(page.get("items")).hasSize(2);
            assertThat(page.get("items").get(0).get("failed").asLong()).isEqualTo(1);      // newest: FFF
            assertThat(page.get("items").get(1).get("flakyPassed").asLong()).isEqualTo(1); // then: FP
        }
    }

    private JsonNode getJson(String path) {
        HttpResponse<String> response = get(path);
        assertThat(response.statusCode()).as(path + " → " + response.body()).isEqualTo(200);
        return JSON.readTree(response.body());
    }

    private static List<String> methods(JsonNode page) {
        return StreamSupport.stream(page.get("items").spliterator(), false)
                .map(item -> item.get("methodName").asString()).toList();
    }

    private static List<String> statuses(JsonNode attempts) {
        return StreamSupport.stream(attempts.spliterator(), false).map(a -> a.get("status").asString()).toList();
    }
}

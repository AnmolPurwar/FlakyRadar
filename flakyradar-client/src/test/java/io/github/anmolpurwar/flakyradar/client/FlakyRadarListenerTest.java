package io.github.anmolpurwar.flakyradar.client;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.anmolpurwar.flakyradar.client.fixtures.AlwaysFails;
import io.github.anmolpurwar.flakyradar.client.fixtures.AlwaysPasses;
import io.github.anmolpurwar.flakyradar.client.fixtures.DataDrivenFlaky;
import io.github.anmolpurwar.flakyradar.client.fixtures.Fixtures;
import io.github.anmolpurwar.flakyradar.client.fixtures.FlakyOnce;
import io.github.anmolpurwar.flakyradar.client.fixtures.ParallelFlaky;
import io.github.anmolpurwar.flakyradar.client.fixtures.SetupFails;
import io.github.anmolpurwar.flakyradar.client.fixtures.SyntheticFlaky;
import io.github.anmolpurwar.flakyradar.client.model.AttemptStatus;
import io.github.anmolpurwar.flakyradar.client.model.Execution;
import io.github.anmolpurwar.flakyradar.client.model.RunReport;
import io.github.anmolpurwar.flakyradar.client.sink.ReportSink;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.testng.TestNG;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.testng.xml.XmlSuite;

/**
 * Runs small fixture test classes in an embedded TestNG with the listener attached, then checks exactly what was
 * recorded. These are the Phase 3 acceptance criteria (docs/roadmap.md).
 */
public class FlakyRadarListenerTest {

    @BeforeMethod
    public void resetFixtures() {
        Fixtures.reset();
    }

    // --- Acceptance: a retried-then-passed test is FAILED(1), PASSED(2), never SKIPPED -------------------------

    @Test
    public void retriedThenPassedIsRecordedAsFailedThenPassed() {
        RunReport report = run(Map.of(), FlakyOnce.class).report;

        List<Execution> attempts = attemptsOf(report, "flaky");
        assertEquals(statuses(attempts), List.of(AttemptStatus.FAILED, AttemptStatus.PASSED));
        assertEquals(numbers(attempts), List.of(1, 2));

        Execution failed = attempts.get(0);
        assertEquals(failed.exceptionType(), "java.lang.AssertionError");
        assertTrue(failed.message().contains("fails on purpose"), failed.message());
        assertTrue(failed.stackTrace().contains("FlakyOnce.flaky"), "stack trace should point at the test");

        Execution passed = attempts.get(1);
        assertNull(passed.exceptionType());
        assertNull(passed.stackTrace());
    }

    @Test
    public void alwaysFailingTestRecordsEveryAttemptUpToMaxRetries() {
        RunReport report = run(Map.of("max-retries", "2"), AlwaysFails.class).report;

        List<Execution> attempts = attemptsOf(report, "broken");
        assertEquals(statuses(attempts), List.of(AttemptStatus.FAILED, AttemptStatus.FAILED, AttemptStatus.FAILED));
        assertEquals(numbers(attempts), List.of(1, 2, 3));
        assertTrue(attempts.stream().allMatch(a -> "java.lang.IllegalStateException".equals(a.exceptionType())));
        assertEquals(report.maxRetries(), 2);
    }

    @Test
    public void zeroMaxRetriesDisablesRetrying() {
        RunReport report = run(Map.of("max-retries", "0"), AlwaysFails.class, FlakyOnce.class).report;

        assertEquals(statuses(attemptsOf(report, "broken")), List.of(AttemptStatus.FAILED));
        assertEquals(statuses(attemptsOf(report, "flaky")), List.of(AttemptStatus.FAILED));
    }

    @Test
    public void passingTestIsOneAttempt() {
        RunReport report = run(Map.of(), AlwaysPasses.class).report;

        assertEquals(statuses(attemptsOf(report, "stable")), List.of(AttemptStatus.PASSED));
    }

    // --- Acceptance: data-provider rows are separate tests ----------------------------------------------------

    @Test
    public void dataProviderRowsAreTrackedAsSeparateTests() {
        RunReport report = run(Map.of(), DataDrivenFlaky.class).report;

        Map<List<String>, List<AttemptStatus>> byParams = attemptsOf(report, "login").stream()
                .collect(Collectors.groupingBy(Execution::parameters,
                        Collectors.mapping(Execution::status, Collectors.toList())));

        assertEquals(byParams.keySet(), Set.of(List.of("standard_user"), List.of("problem_user")));
        byParams.values().forEach(s -> assertEquals(s, List.of(AttemptStatus.FAILED, AttemptStatus.PASSED)));
    }

    // --- Real skips stay SKIPPED ------------------------------------------------------------------------------

    @Test
    public void testSkippedBecauseSetupFailedIsSkippedAndNotRetried() {
        RunReport report = run(Map.of(), SetupFails.class).report;

        List<Execution> attempts = attemptsOf(report, "neverRuns");
        assertEquals(statuses(attempts), List.of(AttemptStatus.SKIPPED));
    }

    @Test
    public void syntheticAnnotationIsRecorded() {
        RunReport report = run(Map.of(), SyntheticFlaky.class, AlwaysPasses.class).report;

        assertTrue(attemptsOf(report, "groundTruth").stream().allMatch(Execution::synthetic));
        assertFalse(attemptsOf(report, "stable").get(0).synthetic());
    }

    // --- Acceptance: no lost or duplicate attempts with 4 threads -------------------------------------------

    @Test
    public void parallelRunLosesNoAttempts() {
        Captured captured = run(Map.of(), XmlSuite.ParallelMode.METHODS, 4, Map.of(), ParallelFlaky.class);
        RunReport report = captured.report;

        assertEquals(report.executions().size(), 16, "8 methods x (1 failed + 1 passed attempt)");
        for (int i = 1; i <= 8; i++) {
            List<Execution> attempts = attemptsOf(report, "m" + i);
            assertEquals(statuses(attempts), List.of(AttemptStatus.FAILED, AttemptStatus.PASSED), "m" + i);
            assertEquals(numbers(attempts), List.of(1, 2), "m" + i);
        }
        assertEquals(report.parallelThreads(), 4);
        long threads = report.executions().stream().map(Execution::threadName).distinct().count();
        assertTrue(threads > 1, "expected attempts on several threads, got " + threads);
    }

    // --- Acceptance: output JSON matches the API contract ----------------------------------------------------

    @Test
    public void jsonHasExactlyTheFieldsOfTheApiContract() throws IOException {
        Map<String, String> githubEnv = Map.of(
                "GITHUB_ACTIONS", "true",
                "GITHUB_EVENT_NAME", "schedule",
                "GITHUB_RUN_ID", "12345678",
                "GITHUB_SHA", "2af9a59",
                "GITHUB_REF_NAME", "main");
        Captured captured = run(Map.of("environment", "saucedemo", "browser", "chrome"),
                XmlSuite.ParallelMode.NONE, 1, githubEnv, FlakyOnce.class);

        JsonNode actual = JsonCodec.MAPPER.readTree(captured.json);
        JsonNode contract = contractExample();

        assertEquals(fieldNames(actual), fieldNames(contract), "top-level fields");
        assertEquals(fieldNames(actual.get("executions").get(0)), fieldNames(contract.get("executions").get(0)),
                "fields of a FAILED attempt");
        assertEquals(fieldNames(actual.get("executions").get(1)), fieldNames(contract.get("executions").get(1)),
                "fields of a PASSED attempt");

        assertEquals(actual.get("trigger").asText(), "nightly", "schedule event -> nightly");
        assertEquals(actual.get("ciRunId").asText(), "12345678");
        assertTrue(actual.get("startedAt").isTextual() && actual.get("startedAt").asText().endsWith("Z"),
                "timestamps must be ISO-8601 UTC strings, was " + actual.get("startedAt"));
        assertEquals(actual.get("executions").get(0).get("status").asText(), "FAILED");
    }

    @Test
    public void localRunHasLocalTriggerAndNoCiFields() throws IOException {
        Captured captured = run(Map.of(), AlwaysPasses.class);

        JsonNode json = JsonCodec.MAPPER.readTree(captured.json);
        assertEquals(json.get("trigger").asText(), "local");
        assertFalse(json.has("ciRunId"));
        assertFalse(json.has("gitSha"));
    }

    // --- Robustness ----------------------------------------------------------------------------------------

    @Test
    public void reportIsSerializedAndPublishedExactlyOnce() {
        Captured captured = run(Map.of(), AlwaysPasses.class, FlakyOnce.class);

        assertEquals(captured.sink.calls, 1);
        assertEquals(captured.json, JsonCodec.toBytes(captured.report), "published bytes = the report, serialized once");
    }

    @Test
    public void aFailingSinkNeverBreaksTheTestRun() {
        ReportSink broken = (report, json) -> {
            throw new IOException("disk full");
        };
        FlakyRadarListener listener = new FlakyRadarListener(ClientConfig.of(Map.of()), broken);
        TestNG testng = embeddedTestNG(XmlSuite.ParallelMode.NONE, 1, AlwaysPasses.class);
        testng.addListener(listener);

        testng.run(); // must not throw

        assertEquals(testng.getStatus(), 0, "the tests themselves passed, so the run must still pass");
        assertNotNull(listener.lastReport());
    }

    // --- helpers -------------------------------------------------------------------------------------------

    private static final class CapturingSink implements ReportSink {
        int calls;
        RunReport report;
        byte[] json;

        @Override
        public String publish(RunReport report, byte[] json) {
            calls++;
            this.report = report;
            this.json = json;
            return "memory";
        }
    }

    private record Captured(RunReport report, byte[] json, CapturingSink sink) {
    }

    private static Captured run(Map<String, String> config, Class<?>... testClasses) {
        return run(config, XmlSuite.ParallelMode.NONE, 1, Map.of(), testClasses);
    }

    private static Captured run(Map<String, String> config, XmlSuite.ParallelMode parallel, int threads,
                                Map<String, String> env, Class<?>... testClasses) {
        CapturingSink sink = new CapturingSink();
        TestNG testng = embeddedTestNG(parallel, threads, testClasses);
        testng.addListener(new FlakyRadarListener(ClientConfig.of(config, env), sink));
        testng.run();
        assertEquals(sink.calls, 1, "report should be published once");
        return new Captured(sink.report, sink.json, sink);
    }

    private static TestNG embeddedTestNG(XmlSuite.ParallelMode parallel, int threads, Class<?>... testClasses) {
        TestNG testng = new TestNG(false); // no default HTML/XML reporters
        testng.setVerbose(0);
        testng.setTestClasses(testClasses);
        testng.setParallel(parallel);
        testng.setThreadCount(threads);
        return testng;
    }

    private static List<Execution> attemptsOf(RunReport report, String methodName) {
        List<Execution> attempts = report.executions().stream()
                .filter(e -> e.methodName().equals(methodName))
                .sorted((a, b) -> Integer.compare(a.attemptNumber(), b.attemptNumber()))
                .toList();
        assertFalse(attempts.isEmpty(), "no attempts recorded for " + methodName);
        return attempts;
    }

    private static List<AttemptStatus> statuses(List<Execution> attempts) {
        return attempts.stream().map(Execution::status).toList();
    }

    private static List<Integer> numbers(List<Execution> attempts) {
        return attempts.stream().map(Execution::attemptNumber).toList();
    }

    private static Set<String> fieldNames(JsonNode node) {
        Set<String> names = new HashSet<>();
        Iterator<String> it = node.fieldNames();
        it.forEachRemaining(names::add);
        return names;
    }

    private static JsonNode contractExample() throws IOException {
        try (InputStream in = FlakyRadarListenerTest.class.getResourceAsStream("/contract/ingest-run-example.json")) {
            assertNotNull(in, "contract example missing");
            return JsonCodec.MAPPER.readTree(in);
        }
    }
}

package io.github.anmolpurwar.flakyradar.api.analytics;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Response shapes of the analytics endpoints (docs/api-contract.md §3). */
public final class AnalyticsViews {

    private AnalyticsViews() {
    }

    public record Page<T>(int page, int size, long totalElements, List<T> items) {
    }

    /** {@code GET /tests/{testId}}: metrics plus the counted runs, newest first. */
    public record TestDetail(TestMetrics test, int window, List<HistoryRun> history) {
    }

    public record HistoryRun(UUID runUuid, Instant runStartedAt, String trigger, String gitSha, String finalStatus,
                             List<Attempt> attempts) {
    }

    public record Attempt(int attemptNumber, String status, long durationMs, String category, Long signatureId) {
    }

    /** A failure signature and how much damage it did in the window. */
    public record Cluster(long signatureId, String category, String exceptionType, String normalizedMessage,
                          String topAppFrame, long attempts, long testsAffected, Instant lastSeenAt,
                          List<ClusterTest> tests) {
    }

    public record ClusterTest(long testId, String className, String methodName, long attempts) {
    }

    public record TestCounts(long total, long stable, long flaky, long broken, long insufficientData) {
    }

    /** {@code GET /overview}. Synthetic tests are excluded from every number. */
    public record Overview(int window, Instant generatedAt, long runsInWindow, TestCounts tests,
                           double overallFlakeRate, long retryCostMs, List<Cluster> topClusters) {
    }
}

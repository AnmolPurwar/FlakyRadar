package io.github.anmolpurwar.flakyradar.api.analytics;

import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Attempt;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Cluster;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.ClusterTest;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.HistoryRun;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Overview;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Page;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.TestCounts;
import io.github.anmolpurwar.flakyradar.api.config.FlakyRadarProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Read-side analytics (ADR-0004: hand-written PostgreSQL for reads). The SQL lives in {@code resources/sql/*.sql}
 * so it can be read, reviewed and {@code EXPLAIN ANALYZE}d as SQL; this class only binds parameters and maps rows.
 */
@Repository
public class AnalyticsQueries {

    static final int TOP_CLUSTERS = 5;

    private static final String METRICS_SQL = load("sql/test-metrics.sql");
    private static final String CLUSTERS_SQL = load("sql/failure-clusters.sql");
    private static final String HISTORY_SQL = load("sql/test-history.sql");

    private final JdbcClient jdbc;
    private final FlakyRadarProperties.Metrics rules;

    public AnalyticsQueries(JdbcClient jdbc, FlakyRadarProperties properties) {
        this.jdbc = jdbc;
        this.rules = properties.metrics();
    }

    // --- tests ------------------------------------------------------------------------------------------------

    public Page<TestMetrics> tests(Classification classification, int window, boolean includeSynthetic,
                                   TestSort sort, int page, int size) {
        String filter = " FROM (" + METRICS_SQL + ") m WHERE (CAST(:classification AS text) IS NULL OR m.classification = :classification)";
        String cls = classification == null ? null : classification.name();

        // count(*) OVER () = total matching rows, computed BEFORE LIMIT, in the same query (the metrics run once)
        record Row(TestMetrics metrics, long total) {
        }
        List<Row> rows = metricsQuery(
                "SELECT m.*, count(*) OVER () AS total_count" + filter
                        + " ORDER BY " + sort.orderBy + " LIMIT :size OFFSET :offset",
                window, includeSynthetic, null)
                .param("classification", cls, Types.VARCHAR)
                .param("size", size)
                .param("offset", (long) page * size)
                .query((rs, i) -> new Row(testMetrics(rs, i), rs.getLong("total_count")))
                .list();

        long total;
        if (!rows.isEmpty()) {
            total = rows.getFirst().total();
        } else if (page == 0) {
            total = 0;
        } else { // past the last page: no row carries the total, so count separately (rare)
            total = metricsQuery("SELECT count(*)" + filter, window, includeSynthetic, null)
                    .param("classification", cls, Types.VARCHAR)
                    .query(Long.class).single();
        }
        return new Page<>(page, size, total, rows.stream().map(Row::metrics).toList());
    }

    /** One test, synthetic or not (asking for it by id is explicit). */
    public Optional<TestMetrics> test(long testId, int window) {
        return metricsQuery(METRICS_SQL, window, true, testId)
                .query(AnalyticsQueries::testMetrics)
                .optional();
    }

    public List<HistoryRun> history(long testId, int window) {
        Map<UUID, HistoryRun> runs = new LinkedHashMap<>(); // keeps SQL order: newest run first
        jdbc.sql(HISTORY_SQL)
                .param("testId", testId)
                .param("window", window)
                .query((RowCallbackHandler) rs -> {
                    UUID runUuid = rs.getObject("run_uuid", UUID.class);
                    if (!runs.containsKey(runUuid)) {
                        runs.put(runUuid, new HistoryRun(runUuid, instant(rs, "started_at"), rs.getString("trigger"),
                                rs.getString("git_sha"), rs.getString("final_status"), new ArrayList<>()));
                    }
                    HistoryRun run = runs.get(runUuid);
                    long signature = rs.getLong("failure_signature_id");
                    run.attempts().add(new Attempt(rs.getInt("attempt_number"), rs.getString("status"),
                            rs.getLong("duration_ms"), rs.getString("category"), rs.wasNull() ? null : signature));
                });
        return List.copyOf(runs.values());
    }

    // --- failure clusters --------------------------------------------------------------------------------------

    public List<Cluster> clusters(int window, boolean includeSynthetic, int limit) {
        record Row(long signatureId, String category, String exceptionType, String message, String frame,
                   ClusterTest test, Instant lastSeenAt) {
        }
        List<Row> rows = jdbc.sql(CLUSTERS_SQL)
                .param("window", window)
                .param("includeSynthetic", includeSynthetic)
                .query((rs, i) -> new Row(rs.getLong("signature_id"), rs.getString("category"),
                        rs.getString("exception_type"), rs.getString("normalized_message"), rs.getString("top_app_frame"),
                        new ClusterTest(rs.getLong("test_id"), rs.getString("class_name"), rs.getString("method_name"),
                                rs.getLong("attempts")),
                        instant(rs, "last_seen_at")))
                .list();

        Map<Long, List<Row>> bySignature = new LinkedHashMap<>();
        rows.forEach(r -> bySignature.computeIfAbsent(r.signatureId(), id -> new ArrayList<>()).add(r));

        return bySignature.values().stream()
                .map(group -> {
                    Row first = group.getFirst();
                    List<ClusterTest> tests = group.stream().map(Row::test)
                            .sorted(Comparator.comparingLong(ClusterTest::attempts).reversed()
                                    .thenComparing(ClusterTest::className).thenComparing(ClusterTest::methodName))
                            .toList();
                    return new Cluster(first.signatureId(), first.category(), first.exceptionType(), first.message(),
                            first.frame(), tests.stream().mapToLong(ClusterTest::attempts).sum(), tests.size(),
                            group.stream().map(Row::lastSeenAt).max(Comparator.naturalOrder()).orElseThrow(), tests);
                })
                .sorted(Comparator.comparingLong(Cluster::attempts).reversed()
                        .thenComparing(Cluster::lastSeenAt, Comparator.reverseOrder())
                        .thenComparingLong(Cluster::signatureId))
                .limit(limit)
                .toList();
    }

    // --- overview ------------------------------------------------------------------------------------------------

    public Overview overview(int window) {
        record Totals(TestCounts counts, long flakyRuns, long runs, long retryCostMs) {
        }
        Totals totals = metricsQuery("""
                        SELECT count(*)                                                     AS total,
                               count(*) FILTER (WHERE classification = 'STABLE')            AS stable,
                               count(*) FILTER (WHERE classification = 'FLAKY')             AS flaky,
                               count(*) FILTER (WHERE classification = 'BROKEN')            AS broken,
                               count(*) FILTER (WHERE classification = 'INSUFFICIENT_DATA') AS insufficient,
                               coalesce(sum(flaky_runs), 0)                                 AS flaky_runs,
                               coalesce(sum(runs), 0)                                       AS runs,
                               coalesce(sum(retry_cost_ms), 0)                              AS retry_cost_ms
                        FROM (""" + METRICS_SQL + ") m", window, false, null)
                .query((rs, i) -> new Totals(
                        new TestCounts(rs.getLong("total"), rs.getLong("stable"), rs.getLong("flaky"),
                                rs.getLong("broken"), rs.getLong("insufficient")),
                        rs.getLong("flaky_runs"), rs.getLong("runs"), rs.getLong("retry_cost_ms")))
                .single();

        long runsInWindow = jdbc.sql("""
                        SELECT count(*) FROM (SELECT 1 FROM test_run WHERE trigger IN ('push', 'nightly', 'manual')
                                              ORDER BY started_at DESC LIMIT :window) recent""")
                .param("window", window)
                .query(Long.class).single();

        double overallFlakeRate = totals.runs() == 0 ? 0 : round3((double) totals.flakyRuns() / totals.runs());
        return new Overview(window, Instant.now(), runsInWindow, totals.counts(), overallFlakeRate,
                totals.retryCostMs(), clusters(window, false, TOP_CLUSTERS));
    }

    // --- helpers -------------------------------------------------------------------------------------------------

    /** The metrics SQL (or a query wrapping it) with every parameter it needs bound. */
    private JdbcClient.StatementSpec metricsQuery(String sql, int window, boolean includeSynthetic, Long testId) {
        return jdbc.sql(sql)
                .param("window", window)
                .param("includeSynthetic", includeSynthetic)
                .param("testId", testId, Types.BIGINT)
                .param("minRuns", rules.minRuns())
                .param("brokenStreak", rules.brokenStreak())
                .param("flakeRateThreshold", rules.flakeRateThreshold())
                .param("flipRateThreshold", rules.flipRateThreshold());
    }

    private static TestMetrics testMetrics(ResultSet rs, int rowNum) throws SQLException {
        return new TestMetrics(
                rs.getLong("test_id"),
                rs.getString("class_name"),
                rs.getString("method_name"),
                rs.getString("parameters_display"),
                rs.getBoolean("synthetic"),
                Classification.valueOf(rs.getString("classification")),
                rs.getLong("runs"),
                round3(rs.getDouble("flake_rate")),
                round3(rs.getDouble("flake_rate_wilson_lower")),
                round3(rs.getDouble("hard_failure_rate")),
                round3(rs.getDouble("flip_rate")),
                rs.getLong("retry_cost_ms"),
                instant(rs, "last_run_at"));
    }

    static double round3(double value) {
        return Math.round(value * 1000) / 1000.0;
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static String load(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("missing SQL resource " + path, e);
        }
    }
}

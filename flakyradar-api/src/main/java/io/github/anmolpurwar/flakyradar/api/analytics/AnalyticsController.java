package io.github.anmolpurwar.flakyradar.api.analytics;

import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Cluster;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Overview;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Page;
import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.TestDetail;
import io.github.anmolpurwar.flakyradar.api.config.FlakyRadarProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read endpoints for the dashboard (docs/api-contract.md §3). Open, no API key: read-only data.
 * Invalid parameters (window out of range, unknown classification or sort) → 400 problem+json, via Spring MVC's
 * built-in method validation (no {@code @Validated} on the class: that would switch to proxy-based validation,
 * whose ConstraintViolationException becomes a 500).
 */
@RestController
@RequestMapping("/api/v1")
public class AnalyticsController {

    static final int MAX_WINDOW = 200; // docs/api-contract.md conventions

    private final AnalyticsQueries queries;
    private final int defaultWindow;

    public AnalyticsController(AnalyticsQueries queries, FlakyRadarProperties properties) {
        this.queries = queries;
        this.defaultWindow = properties.metrics().window();
    }

    @GetMapping("/tests")
    public Page<TestMetrics> tests(
            @RequestParam(required = false) Classification classification,
            @RequestParam(required = false) @Min(2) @Max(MAX_WINDOW) Integer window,
            @RequestParam(defaultValue = "false") boolean includeSynthetic,
            @RequestParam(defaultValue = "wilson") TestSort sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return queries.tests(classification, window(window), includeSynthetic, sort, page, size);
    }

    @GetMapping("/tests/{testId}")
    public ResponseEntity<TestDetail> test(
            @PathVariable long testId,
            @RequestParam(required = false) @Min(2) @Max(MAX_WINDOW) Integer window) {
        int w = window(window);
        return ResponseEntity.of(queries.test(testId, w)
                .map(metrics -> new TestDetail(metrics, w, queries.history(testId, w))));
    }

    @GetMapping("/failures/clusters")
    public List<Cluster> clusters(
            @RequestParam(required = false) @Min(2) @Max(MAX_WINDOW) Integer window,
            @RequestParam(defaultValue = "false") boolean includeSynthetic,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return queries.clusters(window(window), includeSynthetic, limit);
    }

    @GetMapping("/overview")
    public Overview overview(@RequestParam(required = false) @Min(2) @Max(MAX_WINDOW) Integer window) {
        return queries.overview(window(window));
    }

    private int window(Integer requested) {
        return requested != null ? requested : defaultWindow;
    }
}

package io.github.anmolpurwar.flakyradar.api.runs;

import io.github.anmolpurwar.flakyradar.api.analytics.AnalyticsViews.Page;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read endpoints for runs (open, no API key). */
@RestController
@RequestMapping("/api/v1/runs")
public class RunController {

    private final RunQueries queries;

    public RunController(RunQueries queries) {
        this.queries = queries;
    }

    @GetMapping
    public Page<RunSummary> list(@RequestParam(defaultValue = "0") @Min(0) int page,
                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return queries.page(page, size);
    }

    @GetMapping("/{runUuid}")
    public ResponseEntity<RunSummary> get(@PathVariable UUID runUuid) {
        return ResponseEntity.of(queries.summary(runUuid)); // 404 when absent
    }
}

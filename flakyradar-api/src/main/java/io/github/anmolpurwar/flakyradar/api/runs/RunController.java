package io.github.anmolpurwar.flakyradar.api.runs;

import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read endpoints for runs (open, no API key). The list endpoint and analytics come in Phase 6. */
@RestController
@RequestMapping("/api/v1/runs")
public class RunController {

    private final RunQueries queries;

    public RunController(RunQueries queries) {
        this.queries = queries;
    }

    @GetMapping("/{runUuid}")
    public ResponseEntity<RunSummary> get(@PathVariable UUID runUuid) {
        return ResponseEntity.of(queries.summary(runUuid)); // 404 when absent
    }
}

package io.github.anmolpurwar.flakyradar.client.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The whole run, i.e. the body of {@code POST /api/v1/runs} (docs/api-contract.md §2).
 * Optional metadata (CI ids, git info) is omitted from the JSON when unknown, e.g. on a developer laptop.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RunReport(
        UUID runUuid,
        String ciRunId,
        String trigger,
        String gitSha,
        String branch,
        String environment,
        String browser,
        Integer parallelThreads,
        Integer maxRetries,
        Instant startedAt,
        Instant finishedAt,
        List<Execution> executions) {

    public RunReport {
        executions = List.copyOf(executions);
    }
}

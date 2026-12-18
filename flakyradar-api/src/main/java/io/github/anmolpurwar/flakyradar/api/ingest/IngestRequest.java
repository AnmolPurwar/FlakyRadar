package io.github.anmolpurwar.flakyradar.api.ingest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Body of {@code POST /api/v1/runs}. Field rules: docs/api-contract.md §2. Wrapper types ({@code Integer}, not
 * {@code int}) so that a MISSING field fails validation instead of silently becoming 0.
 */
public record IngestRequest(
        @NotNull UUID runUuid,
        String ciRunId,
        @NotNull @Pattern(regexp = "push|nightly|manual|local", message = "must be one of push, nightly, manual, local")
        String trigger,
        String gitSha,
        String branch,
        String environment,
        String browser,
        @Min(1) Integer parallelThreads,
        @Min(0) Integer maxRetries,
        @NotNull Instant startedAt,
        Instant finishedAt,
        @NotNull @Size(min = 1, max = 5000) List<@NotNull @Valid Execution> executions) {

    public record Execution(
            @NotBlank String className,
            @NotBlank String methodName,
            List<@NotNull String> parameters,
            boolean synthetic,
            @NotNull @Min(1) @jakarta.validation.constraints.Max(Short.MAX_VALUE) Integer attemptNumber,
            @NotNull @Pattern(regexp = "PASSED|FAILED|SKIPPED", message = "must be one of PASSED, FAILED, SKIPPED")
            String status,
            @NotNull Instant startedAt,
            @NotNull @Min(0) @jakarta.validation.constraints.Max(Integer.MAX_VALUE) Long durationMs,
            String threadName,
            String exceptionType,
            String message,
            String stackTrace) {

        public List<String> parametersOrEmpty() {
            return parameters == null ? List.of() : parameters;
        }
    }
}

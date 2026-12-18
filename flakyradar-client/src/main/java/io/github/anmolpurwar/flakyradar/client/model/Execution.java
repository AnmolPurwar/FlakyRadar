package io.github.anmolpurwar.flakyradar.client.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * One attempt of one test in one run, i.e. one element of {@code executions[]} in the ingest contract
 * (docs/api-contract.md §2). Field names are the JSON names.
 *
 * <p>{@code exceptionType}, {@code message} and {@code stackTrace} are null (and omitted from JSON) unless the
 * attempt failed or was skipped because of an exception.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Execution(
        String className,
        String methodName,
        List<String> parameters,
        boolean synthetic,
        int attemptNumber,
        AttemptStatus status,
        Instant startedAt,
        long durationMs,
        String threadName,
        String exceptionType,
        String message,
        String stackTrace) {

    public Execution {
        parameters = List.copyOf(parameters); // immutable, and fails fast on null
    }
}

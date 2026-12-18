package io.github.anmolpurwar.flakyradar.api.runs;

import java.time.Instant;
import java.util.UUID;

/**
 * One run with per-test outcome counts (docs/api-contract.md §3, {@code GET /runs/{runUuid}}).
 *
 * @param tests       distinct tests in the run
 * @param passed      tests whose FINAL attempt passed (includes flakyPassed)
 * @param failed      tests whose final attempt failed
 * @param skipped     tests whose final attempt was skipped
 * @param flakyPassed tests that passed only after a retry
 * @param attempts    all attempts, retries included
 */
public record RunSummary(
        UUID runUuid,
        String trigger,
        String gitSha,
        String branch,
        Instant startedAt,
        Instant finishedAt,
        long tests,
        long passed,
        long failed,
        long skipped,
        long flakyPassed,
        long attempts) {
}

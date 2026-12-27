package io.github.anmolpurwar.flakyradar.api.analytics;

import java.time.Instant;

/**
 * One test's metrics over its window (docs/metrics.md §2). Rates are rounded to 3 decimals for display; ranking and
 * classification use the exact values (they're done in SQL before rounding).
 *
 * @param runs                  counted runs in the window (n)
 * @param flakeRateWilsonLower  95% Wilson lower bound of the flake rate: the ranking key
 * @param retryCostMs           time spent on attempts that failed and were retried
 */
public record TestMetrics(
        long testId,
        String className,
        String methodName,
        String parameters,
        boolean synthetic,
        Classification classification,
        long runs,
        double flakeRate,
        double flakeRateWilsonLower,
        double hardFailureRate,
        double flipRate,
        long retryCostMs,
        Instant lastRunAt) {
}

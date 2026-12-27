package io.github.anmolpurwar.flakyradar.api.analytics;

/** A test's health class (docs/metrics.md §3). The rules live in {@code sql/test-metrics.sql}. */
public enum Classification {
    STABLE,
    FLAKY,
    BROKEN,
    INSUFFICIENT_DATA
}

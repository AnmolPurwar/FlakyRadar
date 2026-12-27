package io.github.anmolpurwar.flakyradar.api.analytics;

/**
 * Sort orders for {@code GET /tests}. Each maps to a FIXED {@code ORDER BY} clause: user input only selects one of
 * these constants and is never pasted into SQL. Every order ends with {@code test_id} so pages are stable.
 */
public enum TestSort {
    wilson("flake_rate_wilson_lower DESC, flake_rate DESC, runs DESC, class_name, method_name, test_id"),
    flakeRate("flake_rate DESC, runs DESC, class_name, method_name, test_id"),
    retryCost("retry_cost_ms DESC, class_name, method_name, test_id"),
    name("class_name, method_name, parameters_display NULLS FIRST, test_id");

    final String orderBy;

    TestSort(String orderBy) {
        this.orderBy = orderBy;
    }
}

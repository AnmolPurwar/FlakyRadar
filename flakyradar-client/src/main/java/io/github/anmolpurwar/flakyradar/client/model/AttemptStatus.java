package io.github.anmolpurwar.flakyradar.client.model;

/** Outcome of one attempt. A retried attempt is always FAILED (never TestNG's SKIPPED). */
public enum AttemptStatus {
    PASSED,
    FAILED,
    SKIPPED
}

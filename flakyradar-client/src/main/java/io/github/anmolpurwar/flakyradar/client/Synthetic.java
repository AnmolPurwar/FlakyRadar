package io.github.anmolpurwar.flakyradar.client;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a test (method or whole class) as <b>synthetic</b>: deliberately flaky with known behavior, used as ground
 * truth to measure the detector's precision and recall (docs/metrics.md §5). Synthetic tests are stored like any
 * other test but excluded from real KPIs.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface Synthetic {
}

package io.github.anmolpurwar.flakyradar.e2e.synthetic;

import io.github.anmolpurwar.flakyradar.client.Synthetic;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * Ground truth for the flaky-test detector (docs/metrics.md §5). These tests open no browser: each attempt simply
 * passes or fails with a KNOWN probability. After enough nightly runs, the detector's labels are compared against
 * this table to measure precision and recall.
 *
 * <table>
 *   <tr><th>Tests</th><th>Each attempt fails with</th><th>Expected class</th></tr>
 *   <tr><td>{@code stable01..05}</td><td>p = 0</td><td>STABLE</td></tr>
 *   <tr><td>{@code flakyP15a..c}</td><td>p = 0.15</td><td>FLAKY</td></tr>
 *   <tr><td>{@code flakyP40}</td><td>p = 0.40</td><td>FLAKY</td></tr>
 *   <tr><td>{@code brokenAlwaysFails}</td><td>p = 1</td><td>BROKEN</td></tr>
 * </table>
 *
 * <p><b>Reproducible randomness.</b> Each draw is computed from {@code (run seed, test name, attempt number)}, not
 * from a shared generator, so the outcome doesn't depend on thread scheduling. Re-running with
 * {@code -Dflakyradar.synthetic-seed=<seed from the log>} reproduces a run's outcomes exactly.
 *
 * <p>{@link Synthetic} marks these tests so the API keeps them out of every real KPI. They run only in the nightly
 * suite ({@code testng-nightly.xml}), never in the push build.
 */
@Synthetic
@Test(groups = "synthetic")
public class SyntheticFlakinessTest {

    static final String SEED_PROPERTY = "flakyradar.synthetic-seed";

    private static long seed;
    private final Map<String, AtomicInteger> attempts = new ConcurrentHashMap<>();

    @BeforeClass(alwaysRun = true)
    public void chooseSeed() {
        String configured = System.getProperty(SEED_PROPERTY);
        seed = configured != null ? Long.parseLong(configured) : System.nanoTime();
        System.out.println("[flakyradar] synthetic seed = " + seed + " (reproduce with -D" + SEED_PROPERTY + "=" + seed + ")");
    }

    public void stable01() {
        attempt("stable01", 0.0);
    }

    public void stable02() {
        attempt("stable02", 0.0);
    }

    public void stable03() {
        attempt("stable03", 0.0);
    }

    public void stable04() {
        attempt("stable04", 0.0);
    }

    public void stable05() {
        attempt("stable05", 0.0);
    }

    public void flakyP15a() {
        attempt("flakyP15a", 0.15);
    }

    public void flakyP15b() {
        attempt("flakyP15b", 0.15);
    }

    public void flakyP15c() {
        attempt("flakyP15c", 0.15);
    }

    public void flakyP40() {
        attempt("flakyP40", 0.40);
    }

    public void brokenAlwaysFails() {
        attempt("brokenAlwaysFails", 1.0);
    }

    /** One attempt: fails with probability {@code failureProbability}, decided by (seed, test, attempt number). */
    private void attempt(String test, double failureProbability) {
        int attemptNumber = attempts.computeIfAbsent(test, t -> new AtomicInteger()).incrementAndGet();
        double draw = draw(seed, test, attemptNumber);
        if (draw < failureProbability) {
            throw new AssertionError("synthetic failure: " + test + " fails each attempt with p=" + failureProbability
                    + " (attempt " + attemptNumber + ", draw " + String.format("%.3f", draw) + ")");
        }
    }

    /** Uniform in [0, 1), a pure function of its inputs (independent of threads and execution order). */
    static double draw(long seed, String test, int attemptNumber) {
        long mixed = seed * 0x9E3779B97F4A7C15L + test.hashCode() * 31L + attemptNumber;
        return new SplittableRandom(mixed).nextDouble();
    }
}

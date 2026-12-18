package io.github.anmolpurwar.flakyradar.client;

import java.util.concurrent.atomic.AtomicInteger;
import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

/**
 * Retries a failed test up to {@code flakyradar.max-retries} times (default 2, so at most 3 attempts).
 *
 * <p>TestNG creates one analyzer instance per test method (and per data-provider parameter set), so the counter
 * here is per test, not global. {@link FlakyRadarListener} installs this analyzer on every {@code @Test} that
 * doesn't declare its own.
 *
 * <p>Retrying is what HIDES flakiness from a normal report (the build goes green). FlakyRadar keeps the retries
 * but records every attempt, so the flakiness becomes measurable instead.
 */
public class RetryAnalyzer implements IRetryAnalyzer {

    /** Set once by the listener from configuration; TestNG instantiates analyzers itself, so no constructor injection. */
    private static volatile int maxRetries = ClientConfig.DEFAULT_MAX_RETRIES;

    private final AtomicInteger retriesUsed = new AtomicInteger();

    static void setMaxRetries(int value) {
        maxRetries = value;
    }

    public static int maxRetries() {
        return maxRetries;
    }

    @Override
    public boolean retry(ITestResult result) {
        return retriesUsed.getAndIncrement() < maxRetries;
    }
}

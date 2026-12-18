package io.github.anmolpurwar.flakyradar.e2e.driver;

import org.openqa.selenium.WebDriver;

/**
 * One WebDriver per thread.
 *
 * <p>TestNG runs methods in parallel on a thread pool. A shared static WebDriver would let two tests drive the same
 * browser at once, which is a classic source of "flaky" tests that are really race conditions. A {@link ThreadLocal}
 * gives each thread its own browser, and {@link #quit()} always calls {@code remove()} so a pooled thread never
 * reuses a dead driver from a previous test.
 */
public final class DriverManager {

    private static final ThreadLocal<WebDriver> DRIVER = new ThreadLocal<>();

    private DriverManager() {
    }

    public static void start() {
        if (DRIVER.get() != null) {
            throw new IllegalStateException("A WebDriver is already running on thread " + threadName()
                    + "; quit() was not called after the previous test");
        }
        DRIVER.set(DriverFactory.create());
    }

    public static WebDriver driver() {
        WebDriver driver = DRIVER.get();
        if (driver == null) {
            throw new IllegalStateException("No WebDriver on thread " + threadName() + "; was start() called?");
        }
        return driver;
    }

    public static boolean isRunning() {
        return DRIVER.get() != null;
    }

    public static void quit() {
        WebDriver driver = DRIVER.get();
        if (driver == null) {
            return;
        }
        try {
            driver.quit();
        } finally {
            DRIVER.remove();
        }
    }

    private static String threadName() {
        return Thread.currentThread().getName();
    }
}

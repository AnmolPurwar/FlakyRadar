package io.github.anmolpurwar.flakyradar.client.fixtures;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared state for the fixture "test classes" that the client tests run inside an embedded TestNG.
 * Fixture classes are deliberately NOT named *Test, so Surefire doesn't run them directly.
 */
public final class Fixtures {

    private static final Map<String, AtomicInteger> CALLS = new ConcurrentHashMap<>();

    private Fixtures() {
    }

    /** Fails the first time it's called for {@code key}, passes on every later call. */
    public static void failOnFirstCall(String key) {
        if (CALLS.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet() == 1) {
            throw new AssertionError("first attempt of " + key + " fails on purpose");
        }
    }

    public static void reset() {
        CALLS.clear();
    }
}

package io.github.anmolpurwar.flakyradar.client.fixtures;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** The test body never runs because setup fails: TestNG skips it. That's a real SKIP, not a retry. */
public class SetupFails {

    @BeforeMethod
    public void setUp() {
        throw new IllegalStateException("browser could not start");
    }

    @Test
    public void neverRuns() {
        // not reached
    }
}

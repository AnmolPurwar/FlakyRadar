package io.github.anmolpurwar.flakyradar.client.fixtures;

import org.testng.annotations.Test;

/** One test that fails on the first attempt and passes on the retry: the classic flaky test. */
public class FlakyOnce {

    @Test
    public void flaky() {
        Fixtures.failOnFirstCall("FlakyOnce.flaky");
    }
}

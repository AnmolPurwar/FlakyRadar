package io.github.anmolpurwar.flakyradar.client.fixtures;

import io.github.anmolpurwar.flakyradar.client.Synthetic;
import org.testng.annotations.Test;

@Synthetic
public class SyntheticFlaky {

    @Test
    public void groundTruth() {
        Fixtures.failOnFirstCall("SyntheticFlaky.groundTruth");
    }
}

package io.github.anmolpurwar.flakyradar.client.fixtures;

import org.testng.annotations.Test;

public class AlwaysFails {

    @Test
    public void broken() {
        throw new IllegalStateException("element #finish not found after 10 s");
    }
}

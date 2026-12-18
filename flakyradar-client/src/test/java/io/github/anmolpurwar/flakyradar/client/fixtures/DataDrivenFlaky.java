package io.github.anmolpurwar.flakyradar.client.fixtures;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/** Two parameter sets of the same method; each fails once. They must be tracked as two separate tests. */
public class DataDrivenFlaky {

    @DataProvider
    public Object[][] users() {
        return new Object[][] {{"standard_user"}, {"problem_user"}};
    }

    @Test(dataProvider = "users")
    public void login(String user) {
        Fixtures.failOnFirstCall("DataDrivenFlaky.login." + user);
    }
}

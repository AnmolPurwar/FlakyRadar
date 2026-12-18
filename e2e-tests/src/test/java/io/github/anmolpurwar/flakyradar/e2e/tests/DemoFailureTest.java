package io.github.anmolpurwar.flakyradar.e2e.tests;

import static org.testng.Assert.assertEquals;

import io.github.anmolpurwar.flakyradar.e2e.support.SauceDemoUsers;
import io.qameta.allure.Feature;
import org.testng.annotations.Test;

/**
 * Fails on purpose to demonstrate failure reporting (screenshot in Allure). Excluded from the normal suite and
 * run only with: {@code mvnw test -pl e2e-tests -Dtestng.suite=src/test/resources/testng-demo-failure.xml}
 */
@Feature("Reporting demo")
public class DemoFailureTest extends BaseTest {

    @Test(groups = "demo-failure", description = "Deliberately failing test: shows the screenshot-on-failure attachment")
    public void deliberatelyFails() {
        String title = loginPage().loginAs(SauceDemoUsers.STANDARD).title();

        assertEquals(title, "This title does not exist", "deliberate failure for the reporting demo");
    }
}

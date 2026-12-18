package io.github.anmolpurwar.flakyradar.e2e.tests;

import io.github.anmolpurwar.flakyradar.e2e.config.Config;
import io.github.anmolpurwar.flakyradar.e2e.driver.DriverManager;
import io.github.anmolpurwar.flakyradar.e2e.pages.LoginPage;
import io.github.anmolpurwar.flakyradar.e2e.support.Screenshots;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

/**
 * Browser lifecycle for UI tests: a fresh browser per test method (full isolation, safe for parallel runs).
 *
 * <p>{@code alwaysRun = true} makes setup and teardown run even when groups are filtered, and teardown even after
 * a failure, so a failed test never leaks a browser.
 */
public abstract class BaseTest {

    @BeforeMethod(alwaysRun = true)
    public void openBrowser() {
        DriverManager.start();
        DriverManager.driver().get(Config.baseUrl());
    }

    @AfterMethod(alwaysRun = true)
    public void closeBrowser(ITestResult result) {
        try {
            // A retried attempt reaches here as SKIP + wasRetried() (TestNG quirk), but it failed: screenshot it too
            boolean failed = result.getStatus() == ITestResult.FAILURE
                    || (result.getStatus() == ITestResult.SKIP && result.wasRetried());
            if (failed) {
                Screenshots.attach("Screenshot on failure");
            }
        } finally {
            DriverManager.quit();
        }
    }

    protected LoginPage loginPage() {
        return new LoginPage(DriverManager.driver());
    }
}

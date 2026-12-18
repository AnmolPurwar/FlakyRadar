package io.github.anmolpurwar.flakyradar.e2e.driver;

import io.github.anmolpurwar.flakyradar.e2e.config.Config;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.Map;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;

/**
 * Creates WebDriver instances. The only place that knows about local vs. Grid (ADR-0006):
 * test code is identical in both modes, and only {@code grid.url} decides.
 */
final class DriverFactory {

    private DriverFactory() {
    }

    static WebDriver create() {
        String browser = Config.browser();
        if (!"chrome".equalsIgnoreCase(browser)) {
            throw new IllegalStateException("Unsupported browser '" + browser + "'. Only chrome is supported in v1.");
        }
        ChromeOptions options = chromeOptions();

        WebDriver driver = Config.gridUrl()
                .<WebDriver>map(url -> new RemoteWebDriver(toUrl(url), options))
                // Local: Selenium Manager (built into Selenium 4.11+) downloads Chrome for Testing + matching driver
                .orElseGet(() -> new ChromeDriver(options));

        driver.manage().timeouts().pageLoadTimeout(Config.pageLoadTimeout());
        // Implicit wait stays at 0 on purpose: combined with explicit waits it causes unpredictable timeouts.
        return driver;
    }

    private static ChromeOptions chromeOptions() {
        ChromeOptions options = new ChromeOptions();
        if (Config.headless()) {
            options.addArguments("--headless=new");
        }
        // Fixed size so layouts (and screenshots) are the same locally, headless and in CI
        options.addArguments("--window-size=1366,900");
        // Stop Chrome's password manager / "password found in a data breach" dialog, which SauceDemo's demo
        // password triggers and which can cover the page in headed mode.
        options.setExperimentalOption("prefs", Map.of(
                "credentials_enable_service", false,
                "profile.password_manager_enabled", false,
                "profile.password_manager_leak_detection", false));
        return options;
    }

    private static URL toUrl(String url) {
        try {
            return URI.create(url).toURL();
        } catch (MalformedURLException | IllegalArgumentException e) {
            throw new IllegalStateException("Invalid grid.url: " + url, e);
        }
    }
}

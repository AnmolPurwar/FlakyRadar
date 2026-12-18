package io.github.anmolpurwar.flakyradar.e2e.support;

import io.github.anmolpurwar.flakyradar.e2e.driver.DriverManager;
import io.qameta.allure.Allure;
import io.qameta.allure.AttachmentOptions;
import java.io.ByteArrayInputStream;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;

/** Attaches browser screenshots to the Allure report. */
public final class Screenshots {

    private Screenshots() {
    }

    /**
     * Takes a screenshot of the current thread's browser and attaches it to the Allure report.
     * Never throws: a failed screenshot (e.g. the browser already crashed) must not hide the real test failure.
     */
    public static void attach(String name) {
        if (!DriverManager.isRunning()) {
            return;
        }
        try {
            byte[] png = ((TakesScreenshot) DriverManager.driver()).getScreenshotAs(OutputType.BYTES);
            // Allure 3 API (Allure 2 called this addAttachment)
            Allure.attachment(name, "image/png", new ByteArrayInputStream(png), AttachmentOptions.withFileExtension("png"));
        } catch (RuntimeException e) {
            System.err.println("[flakyradar] Could not take screenshot '" + name + "': " + e.getMessage());
        }
    }
}

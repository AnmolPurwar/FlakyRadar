package io.github.anmolpurwar.flakyradar.e2e.pages;

import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Checkout step two: order summary. */
public class CheckoutOverviewPage extends BasePage {

    private static final By SUMMARY = By.className("summary_info");
    private static final By FINISH = By.id("finish");

    public CheckoutOverviewPage(WebDriver driver) {
        super(driver);
        visible(SUMMARY);
    }

    @Step("Finish the order")
    public CheckoutCompletePage finish() {
        click(FINISH);
        return new CheckoutCompletePage(driver);
    }
}

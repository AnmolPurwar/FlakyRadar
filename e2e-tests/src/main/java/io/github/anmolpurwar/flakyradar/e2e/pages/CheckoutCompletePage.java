package io.github.anmolpurwar.flakyradar.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Order confirmation. */
public class CheckoutCompletePage extends BasePage {

    private static final By HEADER = By.className("complete-header");

    public CheckoutCompletePage(WebDriver driver) {
        super(driver);
        visible(HEADER);
    }

    public String header() {
        return text(HEADER);
    }
}

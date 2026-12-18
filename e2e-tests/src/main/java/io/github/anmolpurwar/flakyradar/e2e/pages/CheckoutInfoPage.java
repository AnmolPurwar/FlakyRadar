package io.github.anmolpurwar.flakyradar.e2e.pages;

import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Checkout step one: customer information. */
public class CheckoutInfoPage extends BasePage {

    private static final By FIRST_NAME = By.id("first-name");
    private static final By LAST_NAME = By.id("last-name");
    private static final By POSTAL_CODE = By.id("postal-code");
    private static final By CONTINUE = By.id("continue");

    public CheckoutInfoPage(WebDriver driver) {
        super(driver);
        visible(FIRST_NAME);
    }

    @Step("Enter customer details {firstName} {lastName}, {postalCode}")
    public CheckoutOverviewPage continueWith(String firstName, String lastName, String postalCode) {
        type(FIRST_NAME, firstName);
        type(LAST_NAME, lastName);
        type(POSTAL_CODE, postalCode);
        click(CONTINUE);
        return new CheckoutOverviewPage(driver);
    }
}

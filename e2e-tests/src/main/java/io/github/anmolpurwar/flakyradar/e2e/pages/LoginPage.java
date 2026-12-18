package io.github.anmolpurwar.flakyradar.e2e.pages;

import io.github.anmolpurwar.flakyradar.e2e.config.Config;
import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public class LoginPage extends BasePage {

    private static final By USERNAME = By.id("user-name");
    private static final By PASSWORD = By.id("password");
    private static final By LOGIN_BUTTON = By.id("login-button");
    private static final By ERROR = By.cssSelector("[data-test='error']");

    public LoginPage(WebDriver driver) {
        super(driver);
        visible(LOGIN_BUTTON); // page is ready
    }

    /** Happy path: logs in with the shared demo password and lands on the product list. */
    @Step("Log in as {username}")
    public InventoryPage loginAs(String username) {
        submit(username, Config.sauceDemoPassword());
        return new InventoryPage(driver);
    }

    /** For negative tests: submits the form and stays on the login page. */
    @Step("Attempt login as {username}")
    public LoginPage attemptLogin(String username, String password) {
        submit(username, password);
        return this;
    }

    @Step("Read login error message")
    public String errorMessage() {
        return text(ERROR);
    }

    private void submit(String username, String password) {
        type(USERNAME, username);
        type(PASSWORD, password);
        click(LOGIN_BUTTON);
    }
}

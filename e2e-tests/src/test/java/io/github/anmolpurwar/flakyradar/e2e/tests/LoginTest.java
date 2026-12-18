package io.github.anmolpurwar.flakyradar.e2e.tests;

import static org.testng.Assert.assertEquals;

import io.github.anmolpurwar.flakyradar.e2e.config.Config;
import io.github.anmolpurwar.flakyradar.e2e.pages.InventoryPage;
import io.github.anmolpurwar.flakyradar.e2e.support.SauceDemoUsers;
import io.qameta.allure.Feature;
import org.testng.annotations.Test;

@Feature("Login")
public class LoginTest extends BaseTest {

    @Test(description = "Standard user logs in and sees the product list")
    public void standardUserCanLogIn() {
        InventoryPage inventory = loginPage().loginAs(SauceDemoUsers.STANDARD);

        assertEquals(inventory.title(), "Products");
    }

    @Test(description = "Locked-out user sees an error and is not logged in")
    public void lockedOutUserSeesError() {
        String error = loginPage()
                .attemptLogin(SauceDemoUsers.LOCKED_OUT, Config.sauceDemoPassword())
                .errorMessage();

        assertEquals(error, "Epic sadface: Sorry, this user has been locked out.");
    }
}

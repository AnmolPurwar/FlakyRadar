package io.github.anmolpurwar.flakyradar.e2e.tests;

import static org.testng.Assert.assertEquals;

import io.github.anmolpurwar.flakyradar.e2e.support.SauceDemoUsers;
import io.qameta.allure.Feature;
import org.testng.annotations.Test;

@Feature("Checkout")
public class CheckoutTest extends BaseTest {

    @Test(description = "A user can buy a product end to end and sees the order confirmation")
    public void completeOrder() {
        String confirmation = loginPage()
                .loginAs(SauceDemoUsers.STANDARD)
                .addToCart("sauce-labs-backpack")
                .openCart()
                .checkout()
                .continueWith("Ada", "Lovelace", "560001")
                .finish()
                .header();

        assertEquals(confirmation, "Thank you for your order!");
    }
}

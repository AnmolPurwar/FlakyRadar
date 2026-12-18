package io.github.anmolpurwar.flakyradar.e2e.tests;

import static org.testng.Assert.assertEquals;

import io.github.anmolpurwar.flakyradar.e2e.pages.InventoryPage;
import io.github.anmolpurwar.flakyradar.e2e.support.SauceDemoUsers;
import io.qameta.allure.Feature;
import java.util.List;
import org.testng.annotations.Test;

@Feature("Cart")
public class CartTest extends BaseTest {

    @Test(description = "Adding two products updates the cart badge and lists both items in the cart")
    public void addTwoProductsToCart() {
        InventoryPage inventory = loginPage()
                .loginAs(SauceDemoUsers.STANDARD)
                .addToCart("sauce-labs-backpack")
                .addToCart("sauce-labs-bike-light");

        assertEquals(inventory.cartBadgeCount(), 2, "cart badge");
        assertEquals(inventory.openCart().itemNames(),
                List.of("Sauce Labs Backpack", "Sauce Labs Bike Light"), "cart items");
    }
}

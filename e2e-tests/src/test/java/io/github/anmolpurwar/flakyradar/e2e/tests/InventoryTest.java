package io.github.anmolpurwar.flakyradar.e2e.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;

import io.github.anmolpurwar.flakyradar.e2e.pages.InventoryPage.SortOption;
import io.github.anmolpurwar.flakyradar.e2e.support.SauceDemoUsers;
import io.qameta.allure.Feature;
import java.math.BigDecimal;
import java.util.List;
import org.testng.annotations.Test;

@Feature("Inventory")
public class InventoryTest extends BaseTest {

    @Test(description = "Sorting by price (low to high) orders products by ascending price")
    public void sortByPriceLowToHigh() {
        List<BigDecimal> prices = loginPage()
                .loginAs(SauceDemoUsers.STANDARD)
                .sortBy(SortOption.PRICE_LOW_TO_HIGH)
                .prices();

        assertFalse(prices.isEmpty(), "no prices found");
        assertEquals(prices, prices.stream().sorted().toList(), "prices not in ascending order");
    }
}

package io.github.anmolpurwar.flakyradar.e2e.pages;

import io.qameta.allure.Step;
import java.math.BigDecimal;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;

/** The product list shown after login. */
public class InventoryPage extends BasePage {

    private static final By TITLE = By.className("title");
    private static final By INVENTORY_LIST = By.className("inventory_list");
    private static final By ITEM_PRICE = By.className("inventory_item_price");
    private static final By SORT_SELECT = By.className("product_sort_container");
    private static final By ACTIVE_SORT_LABEL = By.className("active_option");
    private static final By CART_BADGE = By.className("shopping_cart_badge");
    private static final By CART_LINK = By.className("shopping_cart_link");

    public InventoryPage(WebDriver driver) {
        super(driver);
        visible(INVENTORY_LIST); // login finished and products rendered
    }

    public String title() {
        return text(TITLE);
    }

    @Step("Sort products by \"{option.label}\"")
    public InventoryPage sortBy(SortOption option) {
        new Select(visible(SORT_SELECT)).selectByValue(option.value());
        // Wait for the result, not for time: the label changes once the list has been re-sorted
        wait.until(ExpectedConditions.textToBe(ACTIVE_SORT_LABEL, option.label()));
        return this;
    }

    public List<BigDecimal> prices() {
        return allVisible(ITEM_PRICE).stream()
                .map(WebElement::getText)
                .map(text -> new BigDecimal(text.replace("$", "").trim()))
                .toList();
    }

    /**
     * Adds a product by its id slug, e.g. {@code "sauce-labs-backpack"}. Waits until the button has turned into
     * "Remove", which proves the cart was updated before the next step runs.
     */
    @Step("Add \"{productSlug}\" to the cart")
    public InventoryPage addToCart(String productSlug) {
        click(By.id("add-to-cart-" + productSlug));
        visible(By.id("remove-" + productSlug));
        return this;
    }

    public int cartBadgeCount() {
        return Integer.parseInt(text(CART_BADGE));
    }

    @Step("Open the cart")
    public CartPage openCart() {
        click(CART_LINK);
        return new CartPage(driver);
    }

    /** Values and visible labels of SauceDemo's sort dropdown. */
    public enum SortOption {
        NAME_A_TO_Z("az", "Name (A to Z)"),
        NAME_Z_TO_A("za", "Name (Z to A)"),
        PRICE_LOW_TO_HIGH("lohi", "Price (low to high)"),
        PRICE_HIGH_TO_LOW("hilo", "Price (high to low)");

        private final String value;
        private final String label;

        SortOption(String value, String label) {
            this.value = value;
            this.label = label;
        }

        public String value() {
            return value;
        }

        public String label() {
            return label;
        }
    }
}

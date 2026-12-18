package io.github.anmolpurwar.flakyradar.e2e.pages;

import io.qameta.allure.Step;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

public class CartPage extends BasePage {

    private static final By CART_LIST = By.className("cart_list");
    private static final By ITEM_NAME = By.className("inventory_item_name");
    private static final By CHECKOUT = By.id("checkout");

    public CartPage(WebDriver driver) {
        super(driver);
        visible(CART_LIST);
    }

    public List<String> itemNames() {
        return allVisible(ITEM_NAME).stream().map(WebElement::getText).map(String::trim).toList();
    }

    @Step("Go to checkout")
    public CheckoutInfoPage checkout() {
        click(CHECKOUT);
        return new CheckoutInfoPage(driver);
    }
}

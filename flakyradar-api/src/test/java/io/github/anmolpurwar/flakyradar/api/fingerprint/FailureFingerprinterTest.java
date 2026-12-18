package io.github.anmolpurwar.flakyradar.api.fingerprint;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FailureFingerprinterTest {

    private final FailureFingerprinter fingerprinter =
            new FailureFingerprinter(List.of("io.github.anmolpurwar.flakyradar.e2e"));

    private static final String TIMEOUT = "org.openqa.selenium.TimeoutException";

    private static String trace(int line) {
        return TIMEOUT + ": boom\n"
                + "\tat org.openqa.selenium.support.ui.WebDriverWait.timeoutException(WebDriverWait.java:84)\n"
                + "\tat io.github.anmolpurwar.flakyradar.e2e.pages.CheckoutPage.finish(CheckoutPage.java:" + line + ")\n"
                + "\tat io.github.anmolpurwar.flakyradar.e2e.tests.CheckoutTest.completeOrder(CheckoutTest.java:20)\n";
    }

    @Test
    void sameFailureWithDifferentRunDetailsGetsTheSameFingerprint() {
        Fingerprint a = fingerprinter.fingerprint(TIMEOUT,
                "Expected condition failed: waiting for visibility of By.id: finish (tried for 10 second(s) with 500 milliseconds interval)\n"
                        + "Build info: version: '4.55.0'\nSession ID: 3f2a9c0e1b7d4e6f8a9b0c1d2e3f4a5b",
                trace(42));
        Fingerprint b = fingerprinter.fingerprint(TIMEOUT,
                "Expected condition failed: waiting for visibility of By.id: finish (tried for 15 second(s) with 250 milliseconds interval)\n"
                        + "Build info: version: '4.56.1'\nSession ID: 99aa00bb11cc22dd33ee44ff55aa66bb",
                trace(57)); // page object edited: different line number

        assertThat(a.hash()).isEqualTo(b.hash());
        assertThat(a.category()).isEqualTo(FailureCategory.TIMEOUT);
        assertThat(a.topAppFrame()).isEqualTo("io.github.anmolpurwar.flakyradar.e2e.pages.CheckoutPage.finish");
    }

    @Test
    void differentExceptionTypeGivesDifferentFingerprint() {
        String message = "no such element: Unable to locate element";
        Fingerprint timeout = fingerprinter.fingerprint(TIMEOUT, message, trace(42));
        Fingerprint noSuch = fingerprinter.fingerprint("org.openqa.selenium.NoSuchElementException", message, trace(42));

        assertThat(timeout.hash()).isNotEqualTo(noSuch.hash());
    }

    @Test
    void differentPlaceInTheAppGivesDifferentFingerprint() {
        String other = trace(42).replace("CheckoutPage.finish", "CartPage.checkout");

        assertThat(fingerprinter.fingerprint(TIMEOUT, "boom", trace(42)).hash())
                .isNotEqualTo(fingerprinter.fingerprint(TIMEOUT, "boom", other).hash());
    }

    @Test
    void normalizationReplacesVolatileParts() {
        String normalized = FailureFingerprinter.normalizeMessage(
                "Element <div id=\"cart-3\"> with id 'item_42' not clickable at 0x7ffd5a2b; session 1b4e28ba-2fa1-11d2-883f-0016d3cca427 "
                        + "after 2.5 s, elementId f.4A9E3C1D7B2E8F06");

        assertThat(normalized).isEqualTo(
                "element <div id=<STR>> with id <STR> not clickable at <ID>; session <ID> after <N> s, elementid f.<ID>");
    }

    @Test
    void apostrophesAreNotTreatedAsQuotes() {
        assertThat(FailureFingerprinter.normalizeMessage("element doesn't exist and isn't visible"))
                .isEqualTo("element doesn't exist and isn't visible");
    }

    @Test
    void longMessagesAreCapped() {
        assertThat(FailureFingerprinter.normalizeMessage("x".repeat(2000))).hasSize(FailureFingerprinter.MAX_MESSAGE_LENGTH);
    }

    @Test
    void noAppFrameWhenTraceHasNoneOfOurCode() {
        assertThat(fingerprinter.topAppFrame("java.lang.IllegalStateException\n\tat java.base/java.util.Objects.x(Objects.java:1)\n"))
                .isNull();
    }

    @ParameterizedTest
    @CsvSource({
            "org.openqa.selenium.TimeoutException, TIMEOUT",
            "java.util.concurrent.TimeoutException, TIMEOUT",
            "org.openqa.selenium.StaleElementReferenceException, STALE_ELEMENT",
            "org.openqa.selenium.NoSuchElementException, NO_SUCH_ELEMENT",
            "java.util.NoSuchElementException, OTHER",
            "java.lang.AssertionError, ASSERTION",
            "org.opentest4j.AssertionFailedError, ASSERTION",
            "org.openqa.selenium.SessionNotCreatedException, INFRASTRUCTURE",
            "java.net.SocketTimeoutException, INFRASTRUCTURE",
            "java.net.ConnectException, INFRASTRUCTURE",
            "java.lang.IllegalStateException, OTHER",
    })
    void categoriesComeFromTheExceptionClassName(String type, FailureCategory expected) {
        assertThat(FailureCategory.of(type)).isEqualTo(expected);
    }
}

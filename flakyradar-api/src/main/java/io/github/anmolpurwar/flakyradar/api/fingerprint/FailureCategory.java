package io.github.anmolpurwar.flakyradar.api.fingerprint;

import java.util.Set;

/**
 * Coarse failure categories (the CHECK constraint on {@code failure_signature.category}).
 *
 * <p>The server doesn't have the test project's classes, so categories are decided from the exception's class NAME.
 * Infrastructure is checked first, so e.g. {@code java.net.SocketTimeoutException} counts as infrastructure, not as a
 * page that loaded slowly.
 */
public enum FailureCategory {
    TIMEOUT,
    STALE_ELEMENT,
    NO_SUCH_ELEMENT,
    ASSERTION,
    INFRASTRUCTURE,
    OTHER;

    private static final Set<String> INFRASTRUCTURE_TYPES = Set.of(
            "SessionNotCreatedException",
            "UnreachableBrowserException",
            "NoSuchSessionException",
            "ConnectException",
            "UnknownHostException",
            "SocketTimeoutException",
            "SocketException",
            "HttpTimeoutException");

    private static final Set<String> ASSERTION_TYPES = Set.of(
            "AssertionError",
            "AssertionFailedError",
            "ComparisonFailure",
            "MultipleFailuresError");

    public static FailureCategory of(String exceptionType) {
        if (exceptionType == null || exceptionType.isBlank()) {
            return OTHER;
        }
        String simple = exceptionType.substring(exceptionType.lastIndexOf('.') + 1);
        int nested = simple.lastIndexOf('$');
        if (nested >= 0) {
            simple = simple.substring(nested + 1);
        }

        if (INFRASTRUCTURE_TYPES.contains(simple)) {
            return INFRASTRUCTURE;
        }
        if (simple.endsWith("TimeoutException")) {
            return TIMEOUT;
        }
        if (simple.equals("StaleElementReferenceException")) {
            return STALE_ELEMENT;
        }
        if (simple.equals("NoSuchElementException") && exceptionType.startsWith("org.openqa.selenium")) {
            return NO_SUCH_ELEMENT;
        }
        if (ASSERTION_TYPES.contains(simple)) {
            return ASSERTION;
        }
        return OTHER;
    }
}

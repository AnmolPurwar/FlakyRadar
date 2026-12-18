package io.github.anmolpurwar.flakyradar.e2e.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;

/**
 * Typed access to test configuration.
 *
 * <p>Lookup order for every key (first hit wins):
 * <ol>
 *   <li>JVM system property, e.g. {@code -Dheadless=false}</li>
 *   <li>Environment variable {@code FR_<KEY>}, e.g. {@code FR_GRID_URL} for {@code grid.url} (handy in CI)</li>
 *   <li>{@code e2e.properties} on the classpath (defaults)</li>
 * </ol>
 *
 * <p>Typed getters (instead of {@code get("some.key")} spread across tests) mean a typo is a compile error,
 * and parsing/validation happens in one place.
 */
public final class Config {

    private static final String FILE = "e2e.properties";
    private static final Properties DEFAULTS = loadDefaults();

    private Config() {
    }

    public static String baseUrl() {
        return required("base.url");
    }

    public static String browser() {
        return required("browser");
    }

    public static boolean headless() {
        return Boolean.parseBoolean(required("headless"));
    }

    /** Empty when tests should start a local ChromeDriver; present when they should use Selenium Grid. */
    public static Optional<String> gridUrl() {
        return Optional.ofNullable(lookup("grid.url")).filter(v -> !v.isBlank());
    }

    public static Duration explicitWait() {
        return Duration.ofSeconds(Long.parseLong(required("wait.explicit.seconds")));
    }

    public static Duration pageLoadTimeout() {
        return Duration.ofSeconds(Long.parseLong(required("page.load.timeout.seconds")));
    }

    public static String sauceDemoPassword() {
        return required("saucedemo.password");
    }

    private static String required(String key) {
        String value = lookup(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing config value '" + key + "' (set it in " + FILE
                    + ", as -D" + key + "=..., or as env var " + envName(key) + ")");
        }
        return value.trim();
    }

    private static String lookup(String key) {
        String fromSystem = System.getProperty(key);
        if (fromSystem != null) {
            return fromSystem;
        }
        String fromEnv = System.getenv(envName(key));
        if (fromEnv != null) {
            return fromEnv;
        }
        return DEFAULTS.getProperty(key);
    }

    private static String envName(String key) {
        return "FR_" + key.toUpperCase(Locale.ROOT).replace('.', '_');
    }

    private static Properties loadDefaults() {
        Properties props = new Properties();
        try (InputStream in = Config.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " not found on the classpath");
            }
            props.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + FILE, e);
        }
        return props;
    }
}

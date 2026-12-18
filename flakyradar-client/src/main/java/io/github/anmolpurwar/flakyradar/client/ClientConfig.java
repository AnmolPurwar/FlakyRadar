package io.github.anmolpurwar.flakyradar.client;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Client settings. For each key, a JVM system property {@code flakyradar.<key>} wins over an environment variable
 * {@code FLAKYRADAR_<KEY>}, which wins over the default.
 *
 * <table>
 *   <tr><th>Key</th><th>Default</th><th>Meaning</th></tr>
 *   <tr><td>max-retries</td><td>2</td><td>Extra attempts after a failure (0 disables retries)</td></tr>
 *   <tr><td>output-dir</td><td>target/flakyradar-results</td><td>Where the run JSON is written</td></tr>
 *   <tr><td>environment</td><td>(none)</td><td>Free-form, e.g. "saucedemo"</td></tr>
 *   <tr><td>browser</td><td>(none)</td><td>Free-form, e.g. "chrome"</td></tr>
 *   <tr><td>trigger</td><td>detected</td><td>push / nightly / manual / local</td></tr>
 *   <tr><td>api-url</td><td>(none)</td><td>FlakyRadar API base URL; unset = file only</td></tr>
 *   <tr><td>api-key</td><td>(none)</td><td>Sent as X-API-Key; required when api-url is set</td></tr>
 * </table>
 *
 * <p>Reads from injectable sources so tests can supply their own values instead of mutating global state.
 */
public final class ClientConfig {

    static final int DEFAULT_MAX_RETRIES = 2;
    static final String DEFAULT_OUTPUT_DIR = "target/flakyradar-results";

    private final Function<String, String> systemProperties;
    private final Function<String, String> environment;

    ClientConfig(Function<String, String> systemProperties, Function<String, String> environment) {
        this.systemProperties = systemProperties;
        this.environment = environment;
    }

    public static ClientConfig fromSystem() {
        return new ClientConfig(System::getProperty, System::getenv);
    }

    /** For tests: explicit values (keys like "max-retries"), no environment. */
    static ClientConfig of(Map<String, String> values) {
        return of(values, Map.of());
    }

    /** For tests: explicit values plus a fake environment (e.g. GITHUB_* variables). */
    static ClientConfig of(Map<String, String> values, Map<String, String> environment) {
        return new ClientConfig(name -> values.get(name.replaceFirst("^flakyradar\\.", "")), environment::get);
    }

    public int maxRetries() {
        String raw = get("max-retries").orElse(String.valueOf(DEFAULT_MAX_RETRIES));
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 0) {
                throw new NumberFormatException("negative");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalStateException("flakyradar.max-retries must be a whole number >= 0, was '" + raw + "'", e);
        }
    }

    public Path outputDir() {
        return Path.of(get("output-dir").orElse(DEFAULT_OUTPUT_DIR));
    }

    public Optional<String> environmentName() {
        return get("environment");
    }

    public Optional<String> browser() {
        return get("browser");
    }

    public Optional<String> trigger() {
        return get("trigger");
    }

    /** Base URL of the FlakyRadar API, e.g. http://localhost:8085. When unset, results only go to the file. */
    public Optional<String> apiUrl() {
        return get("api-url");
    }

    public Optional<String> apiKey() {
        return get("api-key");
    }

    /** Raw environment lookup, used for CI detection (GITHUB_* variables). */
    Optional<String> env(String name) {
        return Optional.ofNullable(environment.apply(name)).filter(v -> !v.isBlank());
    }

    private Optional<String> get(String key) {
        String fromProperty = systemProperties.apply("flakyradar." + key);
        if (fromProperty != null && !fromProperty.isBlank()) {
            return Optional.of(fromProperty.trim());
        }
        return env("FLAKYRADAR_" + key.toUpperCase(Locale.ROOT).replace('-', '_')).map(String::trim);
    }
}

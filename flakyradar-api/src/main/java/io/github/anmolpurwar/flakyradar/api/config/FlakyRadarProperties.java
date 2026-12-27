package io.github.anmolpurwar.flakyradar.api.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * {@code flakyradar.*} settings. Spring's relaxed binding also reads them from environment variables, e.g.
 * {@code FLAKYRADAR_API_KEY} → {@code flakyradar.api-key}.
 *
 * <p>The API key has no default on purpose: the application refuses to start without one, rather than running
 * with an open or guessable ingest endpoint.
 *
 * @param apiKey             shared secret expected in the {@code X-API-Key} header of {@code POST /api/v1/runs}
 * @param maxPayloadBytes    largest accepted ingest body (413 above it)
 * @param stackTraceMaxBytes stack traces are truncated to this many UTF-8 bytes (docs/schema.md)
 * @param fingerprint        failure fingerprinting settings
 * @param metrics            flakiness window and classification thresholds (docs/metrics.md §3)
 * @param cors               browser origins allowed to call the read endpoints (the dashboard)
 */
@Validated
@ConfigurationProperties("flakyradar")
public record FlakyRadarProperties(
        @NotBlank(message = "set FLAKYRADAR_API_KEY (or flakyradar.api-key)") String apiKey,
        @DefaultValue("5242880") int maxPayloadBytes,
        @DefaultValue("8192") int stackTraceMaxBytes,
        @DefaultValue Fingerprint fingerprint,
        @DefaultValue @Valid Metrics metrics,
        @DefaultValue Cors cors) {

    /**
     * @param appPackages the stack frame used in the fingerprint is the first one whose class starts with one of these
     */
    public record Fingerprint(@DefaultValue("io.github.anmolpurwar.flakyradar.e2e") List<String> appPackages) {
    }

    /**
     * Classification rules, evaluated in this order (docs/metrics.md §3): fewer than {@code minRuns} runs →
     * INSUFFICIENT_DATA; the latest {@code brokenStreak} runs all FAILED → BROKEN; flake rate ≥
     * {@code flakeRateThreshold} or flip rate ≥ {@code flipRateThreshold} → FLAKY; otherwise STABLE.
     *
     * @param window default number of most recent CI runs per test that the metrics look at
     */
    public record Metrics(
            @DefaultValue("30") @Min(2) int window,
            @DefaultValue("10") @Min(1) int minRuns,
            @DefaultValue("5") @Min(1) int brokenStreak,
            @DefaultValue("0.05") @DecimalMin("0.0") @DecimalMax("1.0") double flakeRateThreshold,
            @DefaultValue("0.10") @DecimalMin("0.0") @DecimalMax("1.0") double flipRateThreshold) {
    }

    /**
     * @param allowedOrigins exact origins (scheme + host + port) whose pages may READ the API from a browser
     */
    public record Cors(@DefaultValue("http://localhost:5173") List<String> allowedOrigins) {
    }
}

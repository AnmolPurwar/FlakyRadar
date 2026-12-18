package io.github.anmolpurwar.flakyradar.api.config;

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
 */
@Validated
@ConfigurationProperties("flakyradar")
public record FlakyRadarProperties(
        @NotBlank(message = "set FLAKYRADAR_API_KEY (or flakyradar.api-key)") String apiKey,
        @DefaultValue("5242880") int maxPayloadBytes,
        @DefaultValue("8192") int stackTraceMaxBytes,
        @DefaultValue Fingerprint fingerprint) {

    /**
     * @param appPackages the stack frame used in the fingerprint is the first one whose class starts with one of these
     */
    public record Fingerprint(@DefaultValue("io.github.anmolpurwar.flakyradar.e2e") List<String> appPackages) {
    }
}

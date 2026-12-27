package io.github.anmolpurwar.flakyradar.api.web;

import io.github.anmolpurwar.flakyradar.api.config.FlakyRadarProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Lets the dashboard (a page on another origin, e.g. GitHub Pages) READ the API from a browser.
 *
 * <p>Only GET/HEAD, only from the configured origins ({@code flakyradar.cors.allowed-origins}). Ingest (POST) is
 * deliberately not allowed cross-origin: it's called server-to-server by CI, never by a browser.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;

    public CorsConfig(FlakyRadarProperties properties) {
        this.allowedOrigins = properties.cors().allowedOrigins().toArray(String[]::new);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "HEAD")
                .maxAge(3600); // browsers may cache the preflight answer for an hour
    }
}

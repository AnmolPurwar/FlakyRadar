package io.github.anmolpurwar.flakyradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;

/** The dashboard on GitHub Pages may read the API from a browser; nothing else cross-origin is allowed. */
class CorsTest extends ApiIntegrationTest {

    private static final String DASHBOARD = "https://anmolpurwar.github.io";

    @Test
    void dashboardOriginMayRead() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/v1/overview"))
                .header("Origin", DASHBOARD).GET());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).hasValue(DASHBOARD);
    }

    @Test
    void otherOriginsAreRefused() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/v1/overview"))
                .header("Origin", "https://evil.example").GET());

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    @Test
    void browsersMayNotPostRunsEvenFromTheDashboard() throws Exception {
        // the preflight a browser sends before a cross-origin POST with a JSON body
        HttpResponse<String> preflight = send(HttpRequest.newBuilder(uri("/api/v1/runs"))
                .header("Origin", DASHBOARD)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type,x-api-key")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()));

        assertThat(preflight.statusCode()).isEqualTo(403);
        assertThat(preflight.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    @Test
    void preflightForReadsIsAllowed() throws Exception {
        HttpResponse<String> preflight = send(HttpRequest.newBuilder(uri("/api/v1/tests"))
                .header("Origin", DASHBOARD)
                .header("Access-Control-Request-Method", "GET")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()));

        assertThat(preflight.statusCode()).isEqualTo(200);
        assertThat(preflight.headers().firstValue("Access-Control-Allow-Origin")).hasValue(DASHBOARD);
        assertThat(preflight.headers().firstValue("Access-Control-Max-Age")).hasValue("3600");
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}

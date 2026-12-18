package io.github.anmolpurwar.flakyradar.client.sink;

import io.github.anmolpurwar.flakyradar.client.model.RunReport;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * POSTs the run to {@code <apiUrl>/api/v1/runs} (docs/api-contract.md §2).
 *
 * <p>Retry policy:
 * <ul>
 *   <li>network error or 5xx → retry (the server or the network had a problem), up to {@code backoff.size() + 1}
 *       attempts. Each retry sends the <b>identical bytes</b>: the API's idempotency check hashes the raw body, so a
 *       retry of a request that actually succeeded is answered 200, not stored twice (ADR-0009);</li>
 *   <li>4xx → no retry: the request itself is wrong (bad key, invalid payload, 409 conflict), so retrying can't help.</li>
 * </ul>
 * The generous request timeout allows for a free-tier host waking up from sleep (architecture.md §7).
 */
public final class HttpReportSink implements ReportSink {

    static final List<Duration> DEFAULT_BACKOFF = List.of(Duration.ofSeconds(2), Duration.ofSeconds(5));

    private final URI endpoint;
    private final String apiKey;
    private final HttpClient client;
    private final List<Duration> backoff;

    public HttpReportSink(String apiUrl, String apiKey) {
        this(apiUrl, apiKey, DEFAULT_BACKOFF);
    }

    HttpReportSink(String apiUrl, String apiKey, List<Duration> backoff) {
        this.endpoint = URI.create(apiUrl.replaceAll("/+$", "") + "/api/v1/runs");
        this.apiKey = apiKey;
        this.backoff = List.copyOf(backoff);
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override
    public String publish(RunReport report, byte[] json) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("X-API-Key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofByteArray(json))
                .build();

        String lastProblem = "not attempted";
        for (int attempt = 1; attempt <= backoff.size() + 1; attempt++) {
            if (attempt > 1) {
                pause(backoff.get(attempt - 2));
            }
            try {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();
                if (status == 200 || status == 201) {
                    return endpoint + " (" + status + (status == 200 ? " already stored" : " created") + ")";
                }
                lastProblem = "HTTP " + status + ": " + abbreviate(response.body());
                if (status < 500) {
                    throw new IOException("API rejected the run, not retrying: " + lastProblem);
                }
            } catch (IOException e) {
                if (e.getMessage() != null && e.getMessage().startsWith("API rejected")) {
                    throw e;
                }
                lastProblem = e.toString();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while sending the run", e);
            }
        }
        throw new IOException("API unreachable after " + (backoff.size() + 1) + " attempts: " + lastProblem);
    }

    private static void pause(Duration duration) throws IOException {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while waiting to retry", e);
        }
    }

    private static String abbreviate(String text) {
        return text == null ? "" : text.length() > 300 ? text.substring(0, 300) + "..." : text;
    }
}

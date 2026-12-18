package io.github.anmolpurwar.flakyradar.client.sink;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import com.sun.net.httpserver.HttpServer;
import io.github.anmolpurwar.flakyradar.client.model.RunReport;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** Uses the JDK's built-in HTTP server as a fake API, so no extra test dependency is needed. */
public class HttpReportSinkTest {

    private static final byte[] JSON = "{\"runUuid\":\"x\"}".getBytes(StandardCharsets.UTF_8);
    private static final RunReport REPORT = new RunReport(UUID.randomUUID(), null, "local", null, null, null, null,
            1, 2, Instant.parse("2026-12-18T02:00:00Z"), Instant.parse("2026-12-18T02:01:00Z"), List.of());

    private HttpServer server;
    private final List<byte[]> receivedBodies = Collections.synchronizedList(new ArrayList<>());
    private final List<String> receivedKeys = Collections.synchronizedList(new ArrayList<>());
    private final List<Integer> responses = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger calls = new AtomicInteger();

    @BeforeMethod
    public void startFakeApi() throws IOException {
        // TestNG reuses ONE instance of this class for all its methods, so reset the per-test state
        calls.set(0);
        receivedBodies.clear();
        receivedKeys.clear();
        responses.clear();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/runs", exchange -> {
            int call = calls.getAndIncrement();
            receivedBodies.add(exchange.getRequestBody().readAllBytes());
            receivedKeys.add(exchange.getRequestHeaders().getFirst("X-API-Key"));
            int status = responses.get(Math.min(call, responses.size() - 1));
            byte[] body = ("{\"status\":" + status + "}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterMethod(alwaysRun = true)
    public void stopFakeApi() {
        server.stop(0);
    }

    private HttpReportSink sink() {
        return new HttpReportSink("http://127.0.0.1:" + server.getAddress().getPort() + "/", "secret",
                List.of(Duration.ZERO, Duration.ZERO));
    }

    @Test
    public void createdOnFirstTry() throws IOException {
        responses.add(201);

        String where = sink().publish(REPORT, JSON);

        assertEquals(calls.get(), 1);
        assertEquals(receivedBodies.get(0), JSON);
        assertEquals(receivedKeys.get(0), "secret");
        assertTrue(where.contains("201"), where);
    }

    @Test
    public void serverErrorIsRetriedWithIdenticalBytes() throws IOException {
        responses.addAll(List.of(503, 502, 201));

        sink().publish(REPORT, JSON);

        assertEquals(calls.get(), 3);
        receivedBodies.forEach(body -> assertEquals(body, JSON, "every retry must send the same bytes"));
    }

    @Test
    public void conflictIsNotRetried() {
        responses.add(409);

        IOException error = expectThrows(IOException.class, () -> sink().publish(REPORT, JSON));

        assertEquals(calls.get(), 1);
        assertTrue(error.getMessage().contains("409"), error.getMessage());
    }

    @Test
    public void unauthorizedIsNotRetried() {
        responses.add(401);

        expectThrows(IOException.class, () -> sink().publish(REPORT, JSON));

        assertEquals(calls.get(), 1);
    }

    @Test
    public void givesUpAfterThreeServerErrors() {
        responses.add(500);

        IOException error = expectThrows(IOException.class, () -> sink().publish(REPORT, JSON));

        assertEquals(calls.get(), 3);
        assertTrue(error.getMessage().contains("after 3 attempts"), error.getMessage());
    }

    @Test
    public void unreachableApiFailsAfterRetries() {
        server.stop(0); // nothing listening any more
        HttpReportSink sink = new HttpReportSink("http://127.0.0.1:" + server.getAddress().getPort(), "secret",
                List.of(Duration.ZERO, Duration.ZERO));

        IOException error = expectThrows(IOException.class, () -> sink.publish(REPORT, JSON));

        assertTrue(error.getMessage().contains("unreachable"), error.getMessage());
    }

    @Test
    public void fileIsWrittenEvenWhenTheApiFails() throws IOException {
        responses.add(401);
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("flakyradar-fallback");
        FileAndApiSink both = new FileAndApiSink(new FileReportSink(dir), sink());

        IOException error = expectThrows(IOException.class, () -> both.publish(REPORT, JSON));

        try (var files = java.nio.file.Files.list(dir)) {
            assertEquals(files.count(), 1L, "fallback file must exist");
        }
        assertTrue(error.getMessage().contains("saved in"), error.getMessage());
    }
}

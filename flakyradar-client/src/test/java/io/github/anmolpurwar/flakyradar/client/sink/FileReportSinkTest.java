package io.github.anmolpurwar.flakyradar.client.sink;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import io.github.anmolpurwar.flakyradar.client.model.RunReport;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.testng.annotations.Test;

public class FileReportSinkTest {

    @Test
    public void writesExactBytesToANamedFileAndLeavesNoTempFiles() throws IOException {
        Path dir = Files.createTempDirectory("flakyradar-sink-test");
        UUID runUuid = UUID.fromString("7f3c2a9e-4b1d-4c8e-9a51-0d2f6b7e8c13");
        RunReport report = new RunReport(runUuid, null, "local", null, null, null, null, 1, 2,
                Instant.parse("2026-12-18T02:00:00Z"), Instant.parse("2026-12-18T02:01:00Z"), List.of());
        byte[] json = "{\"runUuid\":\"7f3c2a9e-4b1d-4c8e-9a51-0d2f6b7e8c13\"}".getBytes(StandardCharsets.UTF_8);

        String where = new FileReportSink(dir.resolve("results")).publish(report, json);

        Path file = Path.of(where);
        assertEquals(file.getFileName().toString(), "run-20261218T020000Z-" + runUuid + ".json");
        assertEquals(Files.readAllBytes(file), json);
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertTrue(files.allMatch(p -> p.equals(file)), "only the final file should remain");
        }
    }
}

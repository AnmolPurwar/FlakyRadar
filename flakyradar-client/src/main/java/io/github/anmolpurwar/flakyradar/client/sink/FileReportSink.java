package io.github.anmolpurwar.flakyradar.client.sink;

import io.github.anmolpurwar.flakyradar.client.model.RunReport;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Writes {@code run-<utc-time>-<runUuid>.json} into a directory.
 *
 * <p>Written to a temp file first and then moved into place, so a reader (or a later upload step) never sees a
 * half-written file, even if the JVM dies mid-write.
 */
public final class FileReportSink implements ReportSink {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private final Path directory;

    public FileReportSink(Path directory) {
        this.directory = directory;
    }

    @Override
    public String publish(RunReport report, byte[] json) throws IOException {
        Files.createDirectories(directory);
        Path target = directory.resolve("run-" + STAMP.format(report.startedAt()) + "-" + report.runUuid() + ".json");
        Path temp = Files.createTempFile(directory, ".run-", ".json.tmp");
        try {
            Files.write(temp, json);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
        return target.toAbsolutePath().toString();
    }
}

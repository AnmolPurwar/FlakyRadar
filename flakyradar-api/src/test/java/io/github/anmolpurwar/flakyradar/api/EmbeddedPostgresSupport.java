package io.github.anmolpurwar.flakyradar.api;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * One real PostgreSQL 16 server per test JVM (ADR-0005), started on first use and stopped at JVM exit.
 * Every Spring test context points its datasource here; Flyway creates the schema on startup.
 */
final class EmbeddedPostgresSupport {

    private static EmbeddedPostgres postgres;

    private EmbeddedPostgresSupport() {
    }

    static synchronized EmbeddedPostgres instance() {
        if (postgres == null) {
            try {
                postgres = EmbeddedPostgres.builder()
                        // Binaries are unpacked here instead of the OS temp dir, whose path may contain spaces
                        // (e.g. C:\Users\FIRST LAST\...), which breaks PostgreSQL's tools on Windows.
                        .setOverrideWorkingDirectory(new File("target/embedded-postgres"))
                        .start();
            } catch (IOException e) {
                throw new UncheckedIOException("Could not start embedded PostgreSQL", e);
            }
            EmbeddedPostgres started = postgres;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    started.close();
                } catch (IOException ignored) {
                    // JVM is exiting anyway
                }
            }));
        }
        return postgres;
    }

    static String jdbcUrl() {
        return instance().getJdbcUrl("postgres", "postgres");
    }
}

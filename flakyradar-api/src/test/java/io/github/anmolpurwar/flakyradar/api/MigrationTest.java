package io.github.anmolpurwar.flakyradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;

/**
 * Upgrades must work on a database that already holds data, like the hosted one: migrate to V1, store rows the way
 * the V1 code did, then upgrade to the latest version and check the existing rows were converted.
 * Runs in its own schema, so it doesn't touch the tables the Spring tests use.
 */
class MigrationTest {

    @Test
    void v2BackfillsRunStartTimeOnExistingAttempts() throws SQLException {
        DataSource db = dataSource();
        try (Connection c = db.getConnection(); Statement s = c.createStatement()) {
            s.execute("DROP SCHEMA IF EXISTS migration_test CASCADE");
        }
        flyway(db, "1").migrate();

        try (Connection c = db.getConnection(); Statement s = c.createStatement()) {
            s.execute("SET search_path TO migration_test");
            s.execute("""
                    INSERT INTO test_run (run_uuid, request_hash, trigger, started_at)
                    VALUES (gen_random_uuid(), repeat('0', 64), 'nightly', '2026-12-20T02:17:00Z')""");
            s.execute("INSERT INTO test_case (class_name, method_name) VALUES ('C', 'm')");
            s.execute("""
                    INSERT INTO test_execution (run_id, test_case_id, attempt_number, status, started_at, duration_ms)
                    VALUES (1, 1, 1, 'FAILED', '2026-12-20T02:18:00Z', 10),
                           (1, 1, 2, 'PASSED', '2026-12-20T02:19:00Z', 10)""");
        }

        flyway(db, null).migrate(); // latest

        try (Connection c = db.getConnection(); Statement s = c.createStatement()) {
            s.execute("SET search_path TO migration_test");
            ResultSet rs = s.executeQuery("""
                    SELECT count(*) FILTER (WHERE run_started_at = timestamptz '2026-12-20T02:17:00Z') AS backfilled,
                           count(*) AS total
                    FROM test_execution""");
            rs.next();
            assertThat(rs.getLong("backfilled")).as("every attempt gets its RUN's start time").isEqualTo(2);
            assertThat(rs.getLong("total")).isEqualTo(2);

            ResultSet nullable = s.executeQuery("""
                    SELECT is_nullable FROM information_schema.columns
                    WHERE table_schema = 'migration_test' AND table_name = 'test_execution'
                      AND column_name = 'run_started_at'""");
            nullable.next();
            assertThat(nullable.getString(1)).isEqualTo("NO");
            s.execute("DROP SCHEMA migration_test CASCADE");
        }
    }

    private static Flyway flyway(DataSource db, String target) {
        var config = Flyway.configure()
                .dataSource(db)
                .schemas("migration_test")
                .locations("classpath:db/migration");
        if (target != null) {
            config.target(target);
        }
        return config.load();
    }

    private static DataSource dataSource() {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setUrl(EmbeddedPostgresSupport.jdbcUrl());
        ds.setUser("postgres");
        ds.setPassword("postgres");
        return ds;
    }
}

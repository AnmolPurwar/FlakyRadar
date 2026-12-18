package io.github.anmolpurwar.flakyradar.api.persistence;

import io.github.anmolpurwar.flakyradar.api.fingerprint.Fingerprint;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * "Get or create" for rows shared across runs: {@code test_case} and {@code failure_signature}.
 *
 * <p>Two runs can be ingested at the same moment and both see a brand-new test. With JPA's "find, then insert if
 * missing", both would insert and one would crash on the UNIQUE constraint. PostgreSQL's
 * {@code INSERT ... ON CONFLICT ... DO UPDATE ... RETURNING id} does find-or-insert as ONE atomic statement, so the
 * race can't happen. (The no-op {@code DO UPDATE} is there because {@code DO NOTHING} returns no row on conflict.)
 *
 * <p>Runs inside the caller's transaction: Spring's JPA transaction manager shares its connection with JDBC.
 */
@Repository
public class SharedRowsDao {

    private final JdbcClient jdbc;

    public SharedRowsDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return the id of the test case, creating it on first sight. {@code synthetic} follows the latest run. */
    public long testCaseId(String className, String methodName, String parametersHash, String parametersDisplay,
                           boolean synthetic) {
        return jdbc.sql("""
                        INSERT INTO test_case (class_name, method_name, parameters_hash, parameters_display, synthetic)
                        VALUES (:className, :methodName, :parametersHash, :parametersDisplay, :synthetic)
                        ON CONFLICT (class_name, method_name, parameters_hash)
                        DO UPDATE SET synthetic = EXCLUDED.synthetic
                        RETURNING id
                        """)
                .param("className", className)
                .param("methodName", methodName)
                .param("parametersHash", parametersHash)
                .param("parametersDisplay", parametersDisplay)
                .param("synthetic", synthetic)
                .query(Long.class)
                .single();
    }

    /** @return the id of the signature with this fingerprint, creating it on first sight. */
    public long failureSignatureId(Fingerprint fingerprint) {
        return jdbc.sql("""
                        INSERT INTO failure_signature (fingerprint, exception_type, normalized_message, top_app_frame, category)
                        VALUES (:fingerprint, :exceptionType, :normalizedMessage, :topAppFrame, :category)
                        ON CONFLICT (fingerprint)
                        DO UPDATE SET fingerprint = EXCLUDED.fingerprint
                        RETURNING id
                        """)
                .param("fingerprint", fingerprint.hash())
                .param("exceptionType", fingerprint.exceptionType())
                .param("normalizedMessage", fingerprint.normalizedMessage())
                .param("topAppFrame", fingerprint.topAppFrame())
                .param("category", fingerprint.category().name())
                .query(Long.class)
                .single();
    }
}

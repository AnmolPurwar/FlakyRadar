package io.github.anmolpurwar.flakyradar.api.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * One attempt of one test in one run ({@code test_execution}, the fact table).
 *
 * <p>Test case and failure signature are referenced by id only (no {@code @ManyToOne}): they are shared rows created
 * with SQL upserts, and loading them as entities here would only add queries.
 */
@Entity
@Table(name = "test_execution")
public class TestExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false, updatable = false)
    private TestRun run;

    @Column(name = "test_case_id", nullable = false, updatable = false)
    private Long testCaseId;

    private short attemptNumber;
    private String status;
    private Instant startedAt;

    /** Copy of the run's start time (V2 migration), so per-test "latest runs" can be read from an index. */
    @Column(name = "run_started_at", nullable = false, updatable = false)
    private Instant runStartedAt;

    private int durationMs;
    private String threadName;

    @Column(name = "failure_signature_id")
    private Long failureSignatureId;

    private String rawException;
    private String rawMessage;
    private String stackTrace;
    private boolean stackTraceTruncated;

    protected TestExecution() {
        // for JPA
    }

    public TestExecution(TestRun run, Long testCaseId, short attemptNumber, String status, Instant startedAt,
                         int durationMs, String threadName, Long failureSignatureId, String rawException,
                         String rawMessage, String stackTrace, boolean stackTraceTruncated) {
        this.run = run;
        this.runStartedAt = run.getStartedAt();
        this.testCaseId = testCaseId;
        this.attemptNumber = attemptNumber;
        this.status = status;
        this.startedAt = startedAt;
        this.durationMs = durationMs;
        this.threadName = threadName;
        this.failureSignatureId = failureSignatureId;
        this.rawException = rawException;
        this.rawMessage = rawMessage;
        this.stackTrace = stackTrace;
        this.stackTraceTruncated = stackTraceTruncated;
    }

    public Long getId() {
        return id;
    }
}

package io.github.anmolpurwar.flakyradar.api.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One suite invocation ({@code test_run}). Written once at ingest, never updated. */
@Entity
@Table(name = "test_run")
public class TestRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // bigserial
    private Long id;

    @Column(name = "run_uuid", nullable = false, unique = true, updatable = false)
    private UUID runUuid;

    @Column(name = "request_hash", nullable = false, updatable = false)
    private String requestHash;

    private String ciRunId;
    private String trigger;
    private String gitSha;
    private String branch;
    private String environment;
    private String browser;
    private Integer parallelThreads;
    private Integer maxRetries;
    private Instant startedAt;
    private Instant finishedAt;

    @Column(name = "ingested_at", insertable = false, updatable = false) // DB default now()
    private Instant ingestedAt;

    protected TestRun() {
        // for JPA
    }

    public TestRun(UUID runUuid, String requestHash, String ciRunId, String trigger, String gitSha, String branch,
                   String environment, String browser, Integer parallelThreads, Integer maxRetries,
                   Instant startedAt, Instant finishedAt) {
        this.runUuid = runUuid;
        this.requestHash = requestHash;
        this.ciRunId = ciRunId;
        this.trigger = trigger;
        this.gitSha = gitSha;
        this.branch = branch;
        this.environment = environment;
        this.browser = browser;
        this.parallelThreads = parallelThreads;
        this.maxRetries = maxRetries;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Long getId() {
        return id;
    }

    public UUID getRunUuid() {
        return runUuid;
    }

    public String getRequestHash() {
        return requestHash;
    }
}

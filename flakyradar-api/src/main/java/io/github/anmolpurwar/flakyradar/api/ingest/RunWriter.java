package io.github.anmolpurwar.flakyradar.api.ingest;

import io.github.anmolpurwar.flakyradar.api.config.FlakyRadarProperties;
import io.github.anmolpurwar.flakyradar.api.fingerprint.FailureFingerprinter;
import io.github.anmolpurwar.flakyradar.api.persistence.SharedRowsDao;
import io.github.anmolpurwar.flakyradar.api.persistence.TestExecution;
import io.github.anmolpurwar.flakyradar.api.persistence.TestExecutionRepository;
import io.github.anmolpurwar.flakyradar.api.persistence.TestRun;
import io.github.anmolpurwar.flakyradar.api.persistence.TestRunRepository;
import io.github.anmolpurwar.flakyradar.api.support.Hashing;
import io.github.anmolpurwar.flakyradar.api.support.Utf8;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores one NEW run with all its attempts in ONE transaction: either everything is saved or nothing is.
 * Server-side derivations happen here: parameters hash, fingerprint + category, stack-trace truncation.
 */
@Component
public class RunWriter {

    private static final String SEPARATOR = "\u001F"; // same separator the client uses

    private final TestRunRepository runs;
    private final TestExecutionRepository executions;
    private final SharedRowsDao sharedRows;
    private final FailureFingerprinter fingerprinter;
    private final int stackTraceMaxBytes;

    public RunWriter(TestRunRepository runs, TestExecutionRepository executions, SharedRowsDao sharedRows,
                     FailureFingerprinter fingerprinter, FlakyRadarProperties properties) {
        this.runs = runs;
        this.executions = executions;
        this.sharedRows = sharedRows;
        this.fingerprinter = fingerprinter;
        this.stackTraceMaxBytes = properties.stackTraceMaxBytes();
    }

    @Transactional
    public IngestResult write(IngestRequest request, String requestHash) {
        // saveAndFlush: the INSERT runs NOW, so a duplicate runUuid fails here (UNIQUE), before any other work
        TestRun run = runs.saveAndFlush(new TestRun(request.runUuid(), requestHash, request.ciRunId(), request.trigger(),
                request.gitSha(), request.branch(), request.environment(), request.browser(),
                request.parallelThreads(), request.maxRetries(), request.startedAt(), request.finishedAt()));

        Map<String, Long> testCaseIds = new HashMap<>(); // each test once per request, not once per attempt
        List<TestExecution> rows = new ArrayList<>(request.executions().size());

        for (IngestRequest.Execution e : request.executions()) {
            List<String> params = e.parametersOrEmpty();
            String paramsHash = params.isEmpty() ? "" : Hashing.sha256Hex(String.join(SEPARATOR, params));
            String key = e.className() + SEPARATOR + e.methodName() + SEPARATOR + paramsHash;
            long testCaseId = testCaseIds.computeIfAbsent(key, k -> sharedRows.testCaseId(
                    e.className(), e.methodName(), paramsHash, params.isEmpty() ? null : params.toString(), e.isSynthetic()));

            // Only FAILED attempts get a signature (DB CHECK); a SKIPPED attempt keeps its raw exception only
            Long signatureId = "FAILED".equals(e.status())
                    ? sharedRows.failureSignatureId(fingerprinter.fingerprint(e.exceptionType(), e.message(), e.stackTrace()))
                    : null;

            Utf8.Truncated trace = Utf8.truncate(e.stackTrace(), stackTraceMaxBytes);
            rows.add(new TestExecution(run, testCaseId, e.attemptNumber().shortValue(), e.status(), e.startedAt(),
                    e.durationMs().intValue(), e.threadName(), signatureId, e.exceptionType(), e.message(),
                    trace.text(), trace.truncated()));
        }
        executions.saveAll(rows);
        return new IngestResult(run.getId(), run.getRunUuid(), rows.size(), true);
    }
}

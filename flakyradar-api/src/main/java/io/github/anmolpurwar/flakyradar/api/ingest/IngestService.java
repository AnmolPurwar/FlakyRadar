package io.github.anmolpurwar.flakyradar.api.ingest;

import io.github.anmolpurwar.flakyradar.api.persistence.TestExecutionRepository;
import io.github.anmolpurwar.flakyradar.api.persistence.TestRun;
import io.github.anmolpurwar.flakyradar.api.persistence.TestRunRepository;
import io.github.anmolpurwar.flakyradar.api.support.Hashing;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Idempotent ingest (ADR-0009):
 * <ol>
 *   <li>hash the raw body;</li>
 *   <li>runUuid already stored? same hash → replay (200), different hash → conflict (409);</li>
 *   <li>otherwise write it in one transaction (201);</li>
 *   <li>if a concurrent request stored the same runUuid in between, the UNIQUE constraint rejects our insert and the
 *       transaction rolls back. We then answer exactly as in step 2.</li>
 * </ol>
 * The database constraint, not this code, is what makes duplicates impossible; the code only gives a nice answer.
 */
@Service
public class IngestService {

    private final PayloadReader reader;
    private final RunWriter writer;
    private final TestRunRepository runs;
    private final TestExecutionRepository executions;

    public IngestService(PayloadReader reader, RunWriter writer, TestRunRepository runs,
                         TestExecutionRepository executions) {
        this.reader = reader;
        this.writer = writer;
        this.runs = runs;
        this.executions = executions;
    }

    public IngestResult ingest(byte[] body) {
        IngestRequest request = reader.read(body);
        String requestHash = Hashing.sha256Hex(body);

        Optional<TestRun> existing = runs.findByRunUuid(request.runUuid());
        if (existing.isPresent()) {
            return replay(existing.get(), requestHash);
        }
        try {
            return writer.write(request, requestHash);
        } catch (DataIntegrityViolationException race) {
            return runs.findByRunUuid(request.runUuid())
                    .map(winner -> replay(winner, requestHash))
                    .orElseThrow(() -> race); // a different constraint failed: a real error
        }
    }

    private IngestResult replay(TestRun stored, String requestHash) {
        if (!stored.getRequestHash().equals(requestHash)) {
            throw new RunConflictException(stored.getRunUuid());
        }
        return new IngestResult(stored.getId(), stored.getRunUuid(), executions.countByRun_Id(stored.getId()), false);
    }
}

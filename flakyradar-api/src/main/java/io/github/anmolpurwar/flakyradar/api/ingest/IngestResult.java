package io.github.anmolpurwar.flakyradar.api.ingest;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.UUID;

/**
 * Response of {@code POST /api/v1/runs}. {@code created} picks the status code (201 new / 200 replay) and is not part
 * of the JSON body, which is identical in both cases.
 */
public record IngestResult(long runId, UUID runUuid, long executionsStored, @JsonIgnore boolean created) {
}

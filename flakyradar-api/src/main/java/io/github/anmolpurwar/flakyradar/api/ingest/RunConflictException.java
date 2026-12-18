package io.github.anmolpurwar.flakyradar.api.ingest;

import java.util.UUID;

/** The runUuid exists but was stored from a DIFFERENT body → 409 (ADR-0009). */
public class RunConflictException extends RuntimeException {

    public RunConflictException(UUID runUuid) {
        super("runUuid " + runUuid + " already exists with a different payload");
    }
}

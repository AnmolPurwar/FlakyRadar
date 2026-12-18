package io.github.anmolpurwar.flakyradar.client.sink;

import io.github.anmolpurwar.flakyradar.client.model.RunReport;
import java.io.IOException;

/**
 * Where a finished run goes. Receives the already-serialized JSON bytes, so every sink sends identical content.
 * Phase 3: {@link FileReportSink}. Phase 4 adds an HTTP sink (POST to the API) with the file as fallback.
 */
public interface ReportSink {

    /** @return a short human-readable description of where the report went (for the log) */
    String publish(RunReport report, byte[] json) throws IOException;
}

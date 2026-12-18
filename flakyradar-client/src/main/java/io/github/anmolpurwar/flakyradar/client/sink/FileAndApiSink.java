package io.github.anmolpurwar.flakyradar.client.sink;

import io.github.anmolpurwar.flakyradar.client.model.RunReport;
import java.io.IOException;

/**
 * Writes the file FIRST (always works offline, and CI keeps it as an artifact), then sends to the API. If the API
 * fails, the file is the fallback: nothing is lost, and it can be re-sent later with the same bytes.
 */
public final class FileAndApiSink implements ReportSink {

    private final ReportSink file;
    private final ReportSink api;

    public FileAndApiSink(ReportSink file, ReportSink api) {
        this.file = file;
        this.api = api;
    }

    @Override
    public String publish(RunReport report, byte[] json) throws IOException {
        String filePath = file.publish(report, json);
        try {
            return filePath + " and " + api.publish(report, json);
        } catch (IOException e) {
            throw new IOException(e.getMessage() + " (the run is saved in " + filePath + ")", e);
        }
    }
}

package io.github.anmolpurwar.flakyradar.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.anmolpurwar.flakyradar.client.model.RunReport;

/** JSON settings for the ingest contract: ISO-8601 timestamps ("2026-12-18T02:00:00Z"), not epoch numbers. */
final class JsonCodec {

    static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private JsonCodec() {
    }

    /**
     * Serializes the report. Called exactly ONCE per run: the same bytes go to the file and (Phase 4) the API, and are
     * reused unchanged on HTTP retries, because the server's idempotency check hashes the raw body (ADR-0009).
     */
    static byte[] toBytes(RunReport report) {
        try {
            return MAPPER.writeValueAsBytes(report);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize the FlakyRadar run report", e);
        }
    }
}

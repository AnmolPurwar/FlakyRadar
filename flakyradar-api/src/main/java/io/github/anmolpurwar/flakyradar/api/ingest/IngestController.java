package io.github.anmolpurwar.flakyradar.api.ingest;

import io.github.anmolpurwar.flakyradar.api.config.FlakyRadarProperties;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code POST /api/v1/runs}: ingest one run. Auth is handled before this by {@code ApiKeyFilter}. */
@RestController
@RequestMapping("/api/v1/runs")
public class IngestController {

    private final IngestService ingestService;
    private final int maxPayloadBytes;

    public IngestController(IngestService ingestService, FlakyRadarProperties properties) {
        this.ingestService = ingestService;
        this.maxPayloadBytes = properties.maxPayloadBytes();
    }

    /** Body taken as raw bytes on purpose: the idempotency hash must be computed over exactly what was sent. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<IngestResult> ingest(@RequestBody byte[] body) {
        if (body.length > maxPayloadBytes) { // also checked earlier via Content-Length; this covers chunked bodies
            throw new PayloadTooLargeException(body.length, maxPayloadBytes);
        }
        IngestResult result = ingestService.ingest(body);
        if (!result.created()) {
            return ResponseEntity.ok(result);
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/v1/runs/" + result.runUuid()))
                .body(result);
    }
}

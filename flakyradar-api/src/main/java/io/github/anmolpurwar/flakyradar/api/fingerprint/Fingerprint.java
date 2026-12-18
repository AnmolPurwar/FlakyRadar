package io.github.anmolpurwar.flakyradar.api.fingerprint;

/** Result of fingerprinting one failure; maps 1:1 to a {@code failure_signature} row. */
public record Fingerprint(
        String hash,
        String exceptionType,
        String normalizedMessage,
        String topAppFrame,
        FailureCategory category) {
}

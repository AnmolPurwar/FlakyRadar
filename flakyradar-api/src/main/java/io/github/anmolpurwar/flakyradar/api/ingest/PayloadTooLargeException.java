package io.github.anmolpurwar.flakyradar.api.ingest;

/** Body bigger than {@code flakyradar.max-payload-bytes} → 413. */
public class PayloadTooLargeException extends RuntimeException {

    public PayloadTooLargeException(long size, long max) {
        super("request body is " + size + " bytes; the limit is " + max);
    }
}

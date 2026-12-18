package io.github.anmolpurwar.flakyradar.api.support;

import java.nio.charset.StandardCharsets;

/** UTF-8 helpers. */
public final class Utf8 {

    private Utf8() {
    }

    /** A string cut to at most {@code maxBytes} UTF-8 bytes. */
    public record Truncated(String text, boolean truncated) {
    }

    /**
     * Cuts {@code text} to at most {@code maxBytes} UTF-8 bytes, preferring to cut at the end of a line (a stack trace
     * then ends on a whole frame), and never splitting a multi-byte character.
     */
    public static Truncated truncate(String text, int maxBytes) {
        if (text == null) {
            return new Truncated(null, false);
        }
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= maxBytes) {
            return new Truncated(text, false);
        }
        // Walk back to a character boundary (UTF-8 continuation bytes look like 10xxxxxx)
        int end = maxBytes;
        while (end > 0 && (bytes[end] & 0xC0) == 0x80) {
            end--;
        }
        String cut = new String(bytes, 0, end, StandardCharsets.UTF_8);
        int lastNewline = cut.lastIndexOf('\n');
        if (lastNewline > 0) {
            cut = cut.substring(0, lastNewline + 1);
        }
        return new Truncated(cut, true);
    }
}

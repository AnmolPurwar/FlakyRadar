package io.github.anmolpurwar.flakyradar.api.fingerprint;

import io.github.anmolpurwar.flakyradar.api.config.FlakyRadarProperties;
import io.github.anmolpurwar.flakyradar.api.support.Hashing;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Turns a raw failure into a stable {@link Fingerprint}, so "the same problem" groups together even when messages
 * contain run-specific details (ids, timings, element references). Rules: docs/api-contract.md §4, ADR-0003.
 *
 * <p>Pure function of its input; no database access, so it's cheap to unit-test and to re-run over history.
 */
@Component
public class FailureFingerprinter {

    static final int MAX_MESSAGE_LENGTH = 500;

    /** Selenium appends environment details after these markers; they differ per machine and are cut off. */
    private static final List<String> SELENIUM_TAIL_MARKERS = List.of(
            "Build info:", "System info:", "Driver info:", "Session ID:", "Capabilities {",
            "For documentation on this error");

    private static final Pattern UUID = Pattern.compile(
            "\\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\b");
    /** 0x-prefixed hex, or 8+ hex chars containing at least one letter (session ids, element ids, hashes). */
    private static final Pattern HEX_ID = Pattern.compile("\\b0x[0-9a-f]+\\b|\\b(?=[0-9a-f]*[a-f])[0-9a-f]{8,}\\b");
    /** "..." or '...'; a ' preceded by a letter is an apostrophe (doesn't), not an opening quote. */
    private static final Pattern QUOTED = Pattern.compile("\"[^\"]*\"|(?<![a-z])'[^']*'");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    /** A stack frame line: "at com.x.Foo.bar(Foo.java:42)" → group 1 = "com.x.Foo.bar". */
    private static final Pattern FRAME = Pattern.compile("^\\s*at\\s+(?:[\\w.$]+/)*([\\w.$<>]+)\\(", Pattern.MULTILINE);

    private final List<String> appPackages;

    @Autowired // two constructors: tell Spring which one to use (the other is for unit tests)
    public FailureFingerprinter(FlakyRadarProperties properties) {
        this(properties.fingerprint().appPackages());
    }

    FailureFingerprinter(List<String> appPackages) {
        this.appPackages = List.copyOf(appPackages);
    }

    public Fingerprint fingerprint(String exceptionType, String message, String stackTrace) {
        String type = exceptionType == null ? "" : exceptionType.trim();
        String normalized = normalizeMessage(message);
        String frame = topAppFrame(stackTrace);
        String hash = Hashing.sha256Hex(type + "\n" + normalized + "\n" + (frame == null ? "" : frame));
        return new Fingerprint(hash, type, normalized, frame, FailureCategory.of(type));
    }

    static String normalizeMessage(String message) {
        if (message == null) {
            return "";
        }
        String text = message;
        for (String marker : SELENIUM_TAIL_MARKERS) {
            int at = text.indexOf(marker);
            if (at >= 0) {
                text = text.substring(0, at);
            }
        }
        text = text.toLowerCase(Locale.ROOT);
        // Order matters: most specific first. Placeholders are UPPER case, so the lower-case patterns that run after
        // them can never match inside a placeholder.
        text = UUID.matcher(text).replaceAll("<ID>");
        text = HEX_ID.matcher(text).replaceAll("<ID>");
        text = QUOTED.matcher(text).replaceAll("<STR>");
        text = NUMBER.matcher(text).replaceAll("<N>");
        text = WHITESPACE.matcher(text).replaceAll(" ").trim();
        return text.length() > MAX_MESSAGE_LENGTH ? text.substring(0, MAX_MESSAGE_LENGTH) : text;
    }

    /** First frame from the tested application's own code, WITHOUT line number (so small edits don't split clusters). */
    String topAppFrame(String stackTrace) {
        if (stackTrace == null) {
            return null;
        }
        Matcher m = FRAME.matcher(stackTrace);
        while (m.find()) {
            String frame = m.group(1);
            for (String pkg : appPackages) {
                if (frame.startsWith(pkg)) {
                    return frame;
                }
            }
        }
        return null;
    }
}

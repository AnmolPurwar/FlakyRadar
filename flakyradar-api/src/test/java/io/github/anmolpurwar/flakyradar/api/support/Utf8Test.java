package io.github.anmolpurwar.flakyradar.api.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class Utf8Test {

    @Test
    void shortTextIsUnchanged() {
        assertThat(Utf8.truncate("at a.B.c(B.java:1)\n", 8192)).isEqualTo(new Utf8.Truncated("at a.B.c(B.java:1)\n", false));
    }

    @Test
    void longTraceIsCutAtALineBoundaryWithinTheLimit() {
        String line = "\tat io.github.Example.method(Example.java:123)\n"; // 47 bytes
        Utf8.Truncated result = Utf8.truncate(line.repeat(500), 8192);

        assertThat(result.truncated()).isTrue();
        assertThat(result.text().getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(8192);
        assertThat(result.text()).endsWith("\n").startsWith(line);
    }

    @Test
    void neverSplitsAMultiByteCharacter() {
        String text = "é".repeat(10); // 2 bytes each, no newlines
        Utf8.Truncated result = Utf8.truncate(text, 5);

        assertThat(result.text()).isEqualTo("éé"); // 4 bytes, not a broken 5th byte
    }

    @Test
    void nullStaysNull() {
        assertThat(Utf8.truncate(null, 10)).isEqualTo(new Utf8.Truncated(null, false));
    }
}

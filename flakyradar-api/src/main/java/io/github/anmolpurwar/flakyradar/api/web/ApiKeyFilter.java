package io.github.anmolpurwar.flakyradar.api.web;

import io.github.anmolpurwar.flakyradar.api.config.FlakyRadarProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Protects every WRITE under {@code /api/}: requires the {@code X-API-Key} header (docs/api-contract.md §1). Read
 * endpoints stay open (read-only demo data). Also rejects oversized bodies by {@code Content-Length} before reading.
 *
 * <p>A servlet filter rather than Spring Security: one static key doesn't need a security framework (architecture.md §5).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ApiKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-Key";

    private final byte[] expectedKey;
    private final long maxPayloadBytes;

    public ApiKeyFilter(FlakyRadarProperties properties) {
        this.expectedKey = properties.apiKey().getBytes(StandardCharsets.UTF_8);
        this.maxPayloadBytes = properties.maxPayloadBytes();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        boolean isApi = request.getRequestURI().startsWith("/api/");
        boolean isRead = HttpMethod.GET.matches(request.getMethod()) || HttpMethod.HEAD.matches(request.getMethod())
                || HttpMethod.OPTIONS.matches(request.getMethod());
        return !isApi || isRead;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String provided = request.getHeader(HEADER);
        // MessageDigest.isEqual compares in constant time: response timing can't reveal how much of a guess was right
        if (provided == null || !MessageDigest.isEqual(expectedKey, provided.getBytes(StandardCharsets.UTF_8))) {
            Problems.write(response, 401, "Unauthorized", "missing or invalid " + HEADER + " header");
            return;
        }
        if (request.getContentLengthLong() > maxPayloadBytes) {
            Problems.write(response, 413, "Payload Too Large",
                    "request body is " + request.getContentLengthLong() + " bytes; the limit is " + maxPayloadBytes);
            return;
        }
        chain.doFilter(request, response);
    }
}

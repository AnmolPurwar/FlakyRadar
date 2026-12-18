package io.github.anmolpurwar.flakyradar.client;

import io.github.anmolpurwar.flakyradar.client.model.AttemptStatus;
import io.github.anmolpurwar.flakyradar.client.model.Execution;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.testng.ITestResult;

/**
 * Collects attempts from many test threads at once.
 *
 * <p>Thread safety without locks: a {@link ConcurrentLinkedQueue} for the attempts, and one {@link AtomicInteger}
 * per test (in a {@link ConcurrentHashMap}) for its attempt number. Attempts of the SAME test never run concurrently
 * (a retry starts only after the previous attempt ended), so numbering them in completion order is correct.
 */
final class RunRecorder {

    private static final char SEPARATOR = '\u001F'; // ASCII "unit separator": can't clash with real parameter text

    private final Queue<Execution> executions = new ConcurrentLinkedQueue<>();
    private final ConcurrentMap<String, AtomicInteger> attemptCounters = new ConcurrentHashMap<>();

    void record(ITestResult result, AttemptStatus status) {
        String className = result.getTestClass().getName();
        String methodName = result.getMethod().getMethodName();
        List<String> parameters = Arrays.stream(result.getParameters()).map(String::valueOf).toList();

        String testKey = className + SEPARATOR + methodName + SEPARATOR + String.join(String.valueOf(SEPARATOR), parameters);
        int attemptNumber = attemptCounters.computeIfAbsent(testKey, k -> new AtomicInteger()).incrementAndGet();

        Throwable error = status == AttemptStatus.PASSED ? null : result.getThrowable();

        executions.add(new Execution(
                className,
                methodName,
                parameters,
                isSynthetic(result),
                attemptNumber,
                status,
                Instant.ofEpochMilli(result.getStartMillis()),
                Math.max(0, result.getEndMillis() - result.getStartMillis()),
                Thread.currentThread().getName(),
                error == null ? null : error.getClass().getName(),
                error == null ? null : error.getMessage(),
                error == null ? null : stackTraceOf(error)));
    }

    /** All attempts so far, ordered by start time (stable output, easier to read and diff). */
    List<Execution> snapshot() {
        return executions.stream()
                .sorted(Comparator.comparing(Execution::startedAt)
                        .thenComparing(Execution::className)
                        .thenComparing(Execution::methodName)
                        .thenComparingInt(Execution::attemptNumber))
                .toList();
    }

    private static boolean isSynthetic(ITestResult result) {
        Class<?> testClass = result.getTestClass().getRealClass();
        return testClass.isAnnotationPresent(Synthetic.class)
                || result.getMethod().getConstructorOrMethod().getMethod().isAnnotationPresent(Synthetic.class);
    }

    private static String stackTraceOf(Throwable error) {
        StringWriter out = new StringWriter();
        error.printStackTrace(new PrintWriter(out));
        return out.toString(); // the API truncates to 8 KB (ADR-0003); the client sends it whole
    }
}

package io.github.anmolpurwar.flakyradar.client;

import io.github.anmolpurwar.flakyradar.client.model.AttemptStatus;
import io.github.anmolpurwar.flakyradar.client.model.RunReport;
import io.github.anmolpurwar.flakyradar.client.sink.FileAndApiSink;
import io.github.anmolpurwar.flakyradar.client.sink.FileReportSink;
import io.github.anmolpurwar.flakyradar.client.sink.HttpReportSink;
import io.github.anmolpurwar.flakyradar.client.sink.ReportSink;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.testng.IAnnotationTransformer;
import org.testng.IExecutionListener;
import org.testng.ISuite;
import org.testng.ISuiteListener;
import org.testng.ITestListener;
import org.testng.ITestResult;
import org.testng.annotations.ITestAnnotation;
import org.testng.internal.annotations.DisabledRetryAnalyzer;
import org.testng.xml.XmlSuite;

/**
 * The one class to register in {@code testng.xml}. It plays four TestNG roles:
 *
 * <ol>
 *   <li>{@link IAnnotationTransformer}: puts {@link RetryAnalyzer} on every {@code @Test} without its own analyzer.</li>
 *   <li>{@link ISuiteListener}: captures the parallel thread count.</li>
 *   <li>{@link ITestListener}: records every attempt. A retried attempt arrives as SKIPPED with
 *       {@code wasRetried() == true} and is recorded as <b>FAILED</b>: it really failed (ADR-0002).</li>
 *   <li>{@link IExecutionListener}: at the very end, builds the {@link RunReport}, serializes it once and hands it to
 *       the {@link ReportSink}.</li>
 * </ol>
 *
 * <p>Reporting must never break or change the test run, so errors while publishing are logged, not thrown.
 */
public class FlakyRadarListener implements IAnnotationTransformer, IExecutionListener, ISuiteListener, ITestListener {

    private final ClientConfig config;
    private final ReportSink sink;
    private final RunRecorder recorder = new RunRecorder();
    private final AtomicInteger parallelThreads = new AtomicInteger(1);
    private final AtomicReference<RunIdentity> run = new AtomicReference<>();
    private volatile RunReport lastReport;

    /** Used by TestNG when the listener is declared in testng.xml. */
    public FlakyRadarListener() {
        this(ClientConfig.fromSystem(), null);
    }

    FlakyRadarListener(ClientConfig config, ReportSink sink) {
        this.config = config;
        this.sink = sink != null ? sink : defaultSink(config);
        RetryAnalyzer.setMaxRetries(config.maxRetries());
    }

    /** Always the file; plus the API when {@code flakyradar.api-url} is set. */
    static ReportSink defaultSink(ClientConfig config) {
        ReportSink file = new FileReportSink(config.outputDir());
        return config.apiUrl()
                .<ReportSink>map(url -> new FileAndApiSink(file, new HttpReportSink(url, config.apiKey().orElseThrow(
                        () -> new IllegalStateException("flakyradar.api-url is set but flakyradar.api-key is not")))))
                .orElse(file);
    }

    // --- 1. retries -----------------------------------------------------------------------------------------

    @Override
    @SuppressWarnings("rawtypes")
    public void transform(ITestAnnotation annotation, Class testClass, Constructor testConstructor, Method testMethod) {
        Class<?> current = annotation.getRetryAnalyzerClass();
        if (current == null || current == DisabledRetryAnalyzer.class) {
            annotation.setRetryAnalyzer(RetryAnalyzer.class);
        }
    }

    // --- 2. run start / suite info ----------------------------------------------------------------------------

    @Override
    public void onExecutionStart() {
        startRunIfNeeded();
    }

    @Override
    public void onStart(ISuite suite) {
        startRunIfNeeded(); // in case onExecutionStart wasn't delivered (depends on how TestNG was launched)
        XmlSuite xml = suite.getXmlSuite();
        int threads = xml.getParallel() != null && xml.getParallel().isParallel() ? xml.getThreadCount() : 1;
        parallelThreads.accumulateAndGet(threads, Math::max);
    }

    // --- 3. attempts -------------------------------------------------------------------------------------------

    @Override
    public void onTestSuccess(ITestResult result) {
        recorder.record(result, AttemptStatus.PASSED);
    }

    @Override
    public void onTestFailure(ITestResult result) {
        recorder.record(result, AttemptStatus.FAILED);
    }

    @Override
    public void onTestFailedButWithinSuccessPercentage(ITestResult result) {
        recorder.record(result, AttemptStatus.FAILED); // the attempt itself failed
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        // TestNG quirk: an attempt that will be retried is reported as SKIPPED. It actually failed.
        recorder.record(result, result.wasRetried() ? AttemptStatus.FAILED : AttemptStatus.SKIPPED);
    }

    // --- 4. publish ---------------------------------------------------------------------------------------------

    @Override
    public void onExecutionFinish() {
        RunIdentity identity = startRunIfNeeded();
        try {
            RunMetadata meta = RunMetadata.detect(config);
            RunReport report = new RunReport(
                    identity.runUuid(),
                    meta.ciRunId(),
                    meta.trigger(),
                    meta.gitSha(),
                    meta.branch(),
                    config.environmentName().orElse(null),
                    config.browser().orElse(null),
                    parallelThreads.get(),
                    RetryAnalyzer.maxRetries(),
                    identity.startedAt(),
                    Instant.now(),
                    recorder.snapshot());
            lastReport = report;

            byte[] json = JsonCodec.toBytes(report); // serialized exactly once (ADR-0009)
            String where = sink.publish(report, json);
            log("run " + report.runUuid() + ": " + report.executions().size() + " attempts -> " + where);
        } catch (Exception e) {
            log("WARNING: could not publish the run report: " + e);
        }
    }

    /** The last report built, for tests and diagnostics. */
    RunReport lastReport() {
        return lastReport;
    }

    private RunIdentity startRunIfNeeded() {
        return run.updateAndGet(existing -> existing != null ? existing : new RunIdentity(UUID.randomUUID(), Instant.now()));
    }

    private static void log(String message) {
        System.out.println("[flakyradar] " + message);
    }

    private record RunIdentity(UUID runUuid, Instant startedAt) {
    }
}

package io.github.anmolpurwar.flakyradar.api;

import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

/** Builds ingest payloads for tests. Shapes follow docs/api-contract.md §2. */
final class RunJson {

    private RunJson() {
    }

    static String run(UUID runUuid, String... executions) {
        return """
                {"runUuid":"%s","ciRunId":"12345678","trigger":"nightly","gitSha":"2af9a59","branch":"main",
                 "environment":"saucedemo","browser":"chrome","parallelThreads":4,"maxRetries":2,
                 "startedAt":"2026-12-18T02:00:00Z","finishedAt":"2026-12-18T02:06:41Z",
                 "executions":[%s]}"""
                .formatted(runUuid, Arrays.stream(executions).collect(Collectors.joining(",")));
    }

    static String passed(String method, int attempt) {
        return """
                {"className":"io.github.anmolpurwar.flakyradar.e2e.CheckoutTest","methodName":"%s","parameters":[],
                 "synthetic":false,"attemptNumber":%d,"status":"PASSED","startedAt":"2026-12-18T02:01:26Z",
                 "durationMs":4120,"threadName":"TestNG-3"}"""
                .formatted(method, attempt);
    }

    static String failed(String method, int attempt, String message) {
        return failed(method, attempt, message, trace());
    }

    static String failed(String method, int attempt, String message, String stackTrace) {
        return """
                {"className":"io.github.anmolpurwar.flakyradar.e2e.CheckoutTest","methodName":"%s","parameters":[],
                 "synthetic":false,"attemptNumber":%d,"status":"FAILED","startedAt":"2026-12-18T02:01:10Z",
                 "durationMs":15234,"threadName":"TestNG-3",
                 "exceptionType":"org.openqa.selenium.TimeoutException","message":"%s","stackTrace":"%s"}"""
                .formatted(method, attempt, message, stackTrace);
    }

    static String trace() {
        return "org.openqa.selenium.TimeoutException: Expected condition failed\\n"
                + "\\tat io.github.anmolpurwar.flakyradar.e2e.pages.CheckoutPage.finish(CheckoutPage.java:42)\\n";
    }

    /** The FAILED-then-PASSED example from the API contract. */
    static String contractExample(UUID runUuid) {
        return run(runUuid,
                failed("completeOrder", 1,
                        "Expected condition failed: waiting for visibility of By.id: finish (tried for 10 second(s) with 500 milliseconds interval)"),
                passed("completeOrder", 2));
    }
}

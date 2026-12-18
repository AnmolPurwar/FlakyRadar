package io.github.anmolpurwar.flakyradar.client;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;

import java.util.Map;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

public class RunMetadataTest {

    @DataProvider
    public Object[][] githubEvents() {
        return new Object[][] {
                {"push", "push"},
                {"pull_request", "push"},
                {"schedule", "nightly"},
                {"workflow_dispatch", "manual"},
        };
    }

    @Test(dataProvider = "githubEvents")
    public void githubEventMapsToTrigger(String event, String expectedTrigger) {
        RunMetadata meta = RunMetadata.detect(ClientConfig.of(Map.of(),
                Map.of("GITHUB_ACTIONS", "true", "GITHUB_EVENT_NAME", event)));

        assertEquals(meta.trigger(), expectedTrigger);
    }

    @Test
    public void pullRequestUsesHeadBranchNotMergeRef() {
        RunMetadata meta = RunMetadata.detect(ClientConfig.of(Map.of(), Map.of(
                "GITHUB_ACTIONS", "true", "GITHUB_EVENT_NAME", "pull_request",
                "GITHUB_REF_NAME", "7/merge", "GITHUB_HEAD_REF", "feature/login")));

        assertEquals(meta.branch(), "feature/login");
    }

    @Test
    public void outsideCiTheRunIsLocal() {
        RunMetadata meta = RunMetadata.detect(ClientConfig.of(Map.of()));

        assertEquals(meta.trigger(), "local");
        assertNull(meta.ciRunId());
        assertNull(meta.gitSha());
    }

    @Test
    public void explicitTriggerWins() {
        RunMetadata meta = RunMetadata.detect(ClientConfig.of(Map.of("trigger", "manual"),
                Map.of("GITHUB_ACTIONS", "true", "GITHUB_EVENT_NAME", "push")));

        assertEquals(meta.trigger(), "manual");
    }

    @Test(expectedExceptions = IllegalStateException.class)
    public void negativeMaxRetriesIsRejected() {
        ClientConfig.of(Map.of("max-retries", "-1")).maxRetries();
    }
}

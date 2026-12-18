package io.github.anmolpurwar.flakyradar.client;

import java.util.Optional;

/**
 * Run metadata detected from the environment. Supports GitHub Actions (the project's CI). Anywhere else the run
 * counts as "local" with no CI or git info, unless set explicitly via {@code flakyradar.trigger}.
 *
 * <p>The trigger matters: metrics only count CI runs (push / nightly / manual), never local ones (docs/metrics.md §1).
 */
record RunMetadata(String trigger, String ciRunId, String gitSha, String branch) {

    static RunMetadata detect(ClientConfig config) {
        boolean githubActions = config.env("GITHUB_ACTIONS").map("true"::equalsIgnoreCase).orElse(false);
        String trigger = config.trigger().orElseGet(() -> githubActions ? githubTrigger(config) : "local");
        if (!githubActions) {
            return new RunMetadata(trigger, null, null, null);
        }
        // On pull requests GITHUB_REF_NAME is "<n>/merge"; GITHUB_HEAD_REF holds the real branch name
        String branch = config.env("GITHUB_HEAD_REF").or(() -> config.env("GITHUB_REF_NAME")).orElse(null);
        return new RunMetadata(trigger,
                config.env("GITHUB_RUN_ID").orElse(null),
                config.env("GITHUB_SHA").orElse(null),
                branch);
    }

    private static String githubTrigger(ClientConfig config) {
        Optional<String> event = config.env("GITHUB_EVENT_NAME");
        return switch (event.orElse("")) {
            case "schedule" -> "nightly";
            case "workflow_dispatch" -> "manual";
            default -> "push"; // push, pull_request, and anything else that runs on code changes
        };
    }
}

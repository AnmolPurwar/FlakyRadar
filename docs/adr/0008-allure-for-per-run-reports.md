# ADR-0008: Allure for per-run reports

- Status: Accepted
- Date: 2026-12-18

## Context
Developers debugging a failed run need steps, screenshots and logs for **that run**. FlakyRadar answers a different
question: which tests are unreliable **across** runs. Allure is the de facto standard Java test report and is widely
expected in SDET roles.

## Decision
Use Allure lightly: `allure-testng`, `@Step` on page-object actions, a screenshot attached on failure, and the CI
report published to GitHub Pages. No custom Allure plugins or history servers.

### Amendment (Phase 1, 2026-12-18): versions
- The **Java integration** is Allure 3 (`allure-testng` 3.2.0). Its API differs from Allure 2: for example,
  `Allure.attachment(name, type, stream, AttachmentOptions)` replaces `addAttachment(...)`.
- The **report generator** used locally is the Java-based **Allure 2 CLI** (2.46.2, in `C:\dev\tools\allure`).
  The Allure 3 generator is Node.js-based, and the local Node (14) is too old. Allure 2's CLI reads the same
  results format. `scripts/allure-report.ps1` builds a single-file report and strips the Google Analytics tag that
  Allure 2 embeds.
- Screenshots are attached in the `@AfterMethod` teardown, so the report shows them under the test's
  "Tear down" section.

## Consequences
- ➕ A clear split: **Allure = one run, in depth; FlakyRadar = many runs, statistically.**
- ➕ Industry-standard tooling that's familiar to reviewers.
- ➖ Requires the AspectJ weaver agent in Surefire's `argLine` and a CI publishing step (about a day of work).
- ➖ Allure has its own basic "flaky" marker; FlakyRadar's README explains why that isn't enough (no statistics,
  classification or clustering).

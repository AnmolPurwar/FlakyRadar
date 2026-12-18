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

## Consequences
- ➕ A clear split: **Allure = one run, in depth; FlakyRadar = many runs, statistically.**
- ➕ Industry-standard tooling that's familiar to reviewers.
- ➖ Requires the AspectJ weaver agent in Surefire's `argLine` and a CI publishing step (about a day of work).
- ➖ Allure has its own basic "flaky" marker; FlakyRadar's README explains why that isn't enough (no statistics,
  classification or clustering).

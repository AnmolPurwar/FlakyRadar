# ADR-0006: Selenium Grid in CI only

- Status: Accepted
- Date: 2026-12-18

## Context
Grid demonstrates distributed execution, but running a hub and nodes locally on an 8 GB laptop costs memory and
setup time with no extra learning beyond what CI shows.

## Decision
- **Local:** direct `ChromeDriver`; Selenium Manager downloads Chrome for Testing and the matching driver.
- **CI:** Selenium Grid (`selenium/standalone-chrome` or hub+node) as a GitHub Actions **service container**;
  tests use `RemoteWebDriver`.
- A single config value (`grid.url` present or not) selects the driver, so test code is identical in both modes.

## Consequences
- ➕ Phase 2 shrinks from ~4 days to ~1; less local resource use.
- ➕ Grid experience is still demonstrated, in the environment that matters (CI).
- ➖ Grid-specific problems only show up in CI. A local Grid via the `selenium-server` JAR stays possible as a debug option.

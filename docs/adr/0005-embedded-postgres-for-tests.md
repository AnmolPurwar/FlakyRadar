# ADR-0005: Embedded PostgreSQL for integration tests

- Status: Accepted
- Date: 2026-12-18

## Context
Integration tests must run against real PostgreSQL. H2 can't run `DISTINCT ON`, `timestamptz` semantics or our
analytics SQL faithfully. Testcontainers is the usual choice but needs Docker. The development laptop (8 GB RAM,
limited disk) doesn't run Docker, and the project was originally planned on a machine where Docker wasn't allowed.

## Decision
Use **Zonky embedded-postgres** (`io.zonky.test:embedded-postgres`), which starts a real PostgreSQL binary inside the
test JVM, for API integration and SQL tests, both locally and in CI.

## Consequences
- ➕ Real PostgreSQL semantics with no Docker; fast startup; the same setup on Windows and Linux CI.
- ➖ The embedded binary's version must be pinned to match production (PostgreSQL 16).
- ➖ Less common than Testcontainers. If Docker becomes available, switching is a small, isolated change
  (one test base class) and would be recorded as a new ADR.

## Amendment (2026-12-18, Phase 4)
- Versions are pinned with `embedded-postgres-binaries-bom` **16.16.0**, matching the PostgreSQL 16 used locally and in CI.
- Zonky unpacks the binaries to the OS temp directory by default. On a Windows account with a space in its name
  (`C:\Users\FIRST LAST\…`), PostgreSQL's tools fail on that path. Tests therefore call
  `setOverrideWorkingDirectory("target/embedded-postgres")`.
- One server per test JVM (a static holder in `EmbeddedPostgresSupport`); tables are truncated between tests.

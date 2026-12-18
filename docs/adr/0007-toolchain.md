# ADR-0007: JDK 21 + Maven Wrapper; Windows development, Linux CI

- Status: Accepted
- Date: 2026-12-18

## Context
Development happens on Windows 11 and CI on Ubuntu. Builds must be reproducible on both without relying on whatever
Maven or JDK happens to be installed.

## Decision
- **JDK 21 LTS (Eclipse Temurin)**, enforced by `maven-enforcer-plugin` (`[21,)`), with `maven.compiler.release=21`.
- **Maven Wrapper** (`mvnw` / `mvnw.cmd`) pinned to Maven 3.9.16; no global Maven needed.
- Plugin versions pinned in the parent POM; dependency versions are added in the phase that first needs them.
- **`.gitattributes`:** LF in the repository; CRLF kept for `.cmd/.bat/.ps1`; LF forced for `mvnw` and `*.sh`.
- Project path without spaces (`C:\dev\flakyradar`), because some tools break on spaces.

### Amendment (Phase 1, 2026-12-18): Surefire pinned to 3.5.x
Surefire 3.6.0+ runs TestNG on the JUnit Platform and rejects `suiteXmlFiles`, so `testng.xml` can't be used.
Suite XML is the standard TestNG way to configure parallelism, groups and listeners, so Surefire is pinned to
**3.5.6** (the newest 3.5.x). Revisit if 3.5.x stops receiving fixes; the alternative is moving parallel/group
config into Surefire properties.

## Consequences
- ➕ `git clone` + `mvnw verify` works anywhere with JDK 21; wrong JDKs fail fast with a clear message.
- ➕ No line-ending bugs between Windows and Linux (e.g. `\r: command not found`).
- ➖ Contributors need JDK 21 installed (CI uses `actions/setup-java`).

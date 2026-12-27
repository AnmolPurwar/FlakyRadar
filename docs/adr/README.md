# Architecture Decision Records

Short records of significant decisions: **Context → Decision → Consequences**. An ADR isn't edited once accepted;
a later ADR supersedes it instead.

| ADR | Title | Status |
|---|---|---|
| [0001](0001-listener-posts-to-api.md) | Listener posts results to an API instead of writing to the database | Accepted |
| [0002](0002-attempt-level-storage.md) | Store every attempt, not just the final status | Accepted |
| [0003](0003-server-side-fingerprinting.md) | Failure fingerprinting on the server, reprocessable | Accepted |
| [0004](0004-jpa-writes-native-sql-analytics.md) | JPA for writes, native SQL for analytics | Accepted (amended) |
| [0005](0005-embedded-postgres-for-tests.md) | Embedded PostgreSQL for integration tests | Accepted (amended) |
| [0006](0006-grid-in-ci-only.md) | Selenium Grid in CI only | Accepted |
| [0007](0007-toolchain.md) | JDK 21 + Maven Wrapper; Windows dev, Linux CI | Accepted |
| [0008](0008-allure-for-per-run-reports.md) | Allure for per-run reports | Accepted |
| [0009](0009-idempotent-ingest-with-request-hash.md) | Idempotent ingest with request hash | Accepted |
| [0010](0010-junit-for-api-tests.md) | JUnit 5 for API tests, TestNG for UI tests | Accepted |
| [0011](0011-free-tier-hosting-render-neon.md) | Free-tier hosting on Render (API) and Neon (PostgreSQL) | Accepted |
| [0012](0012-per-test-window-index.md) | Per-test window read through an index (denormalized run start time) | Accepted |
| [0013](0013-dashboard-stack-and-hosting.md) | Dashboard stack and hosting (React SPA on GitHub Pages, reading the API cross-origin) | Accepted |

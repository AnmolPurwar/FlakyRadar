# ADR-0010: JUnit 5 for API tests, TestNG for UI tests

- Status: Accepted
- Date: 2026-12-18

## Context
The UI suite and `flakyradar-client` use TestNG: the product *is* a TestNG listener, and TestNG's retry analyzer,
listeners and parallel modes are what it measures. The Spring Boot API needs its own tests. Spring Boot's test
support (`spring-boot-starter-test`, `@SpringBootTest`, the test-context framework) is built for JUnit Jupiter and
documented only for it.

## Decision
- `flakyradar-api` tests use **JUnit 5 (Jupiter) + AssertJ**, the Spring Boot default.
- `flakyradar-client` and `e2e-tests` stay on **TestNG**.
- Surefire runs both: it picks the provider per module from the test dependencies on the classpath.

## Consequences
- ➕ Each module uses the framework its ecosystem expects; no fighting Spring's test support.
- ➕ It shows fluency in both frameworks, which matters for SDET roles that meet either one.
- ➖ Two test frameworks in one repo. The rule is simple: the module's runtime decides (TestNG for code that runs
  inside TestNG, JUnit for the Spring service).

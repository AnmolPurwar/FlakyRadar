# ADR-0004: JPA for writes, native SQL for analytics

- Status: Accepted
- Date: 2026-12-18

## Context
Ingest is simple CRUD with validation, which JPA handles well. Analytics needs window functions, `DISTINCT ON`,
conditional aggregates and Wilson-score math. In JPQL/Criteria these are awkward or impossible, and the generated
SQL is hard to tune.

## Decision
- **Writes:** Spring Data JPA entities and repositories.
- **Reads/analytics:** hand-written PostgreSQL via `JdbcTemplate`/`NamedParameterJdbcTemplate`, mapped to Java records.
  The SQL lives in versioned `.sql` resource files and is tested against fixture data.

## Consequences
- ➕ Each tool where it's strongest; analytics SQL is readable, reviewable and tuned with `EXPLAIN ANALYZE`.
- ➕ It shows both ORM and raw-SQL skills.
- ➖ Two data-access styles in one codebase, with a clear rule: JPA for writes, SQL for reads.
- ➖ Native SQL ties analytics to PostgreSQL. That's acceptable, since Postgres is a fixed choice.

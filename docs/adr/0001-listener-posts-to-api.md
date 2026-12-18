# ADR-0001: Listener posts results to an API instead of writing to the database

- Status: Accepted
- Date: 2026-12-18

## Context
The TestNG listener could write rows straight into PostgreSQL over JDBC. That's fewer moving parts, but it means
every test runner (laptops, CI agents) needs database credentials and network access to the DB, and the schema
becomes a contract shared by two codebases.

## Decision
`flakyradar-client` builds **one JSON batch per run** and sends it to `POST /api/v1/runs` with an API key. If the
API can't be reached, it writes the batch to a local JSON file. The listener never touches the database.

## Consequences
- ➕ The database is private to the API, and the JSON contract can stay stable while the schema evolves.
- ➕ Validation, fingerprinting and idempotency live in one place (the server).
- ➕ Test runners need only an HTTPS URL and a key, which is safe to store as a CI secret.
- ➕ One request per run means minimal overhead during the test run itself.
- ➖ An extra service to run and deploy.
- ➖ If the process crashes before the end of the suite, that run's data is lost. A JVM shutdown hook writes the
  file fallback to reduce this.

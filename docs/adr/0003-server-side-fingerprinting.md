# ADR-0003: Failure fingerprinting on the server, reprocessable

- Status: Accepted
- Date: 2026-12-18

## Context
To cluster failures we need a fingerprint that is the same for "the same problem" even when messages contain
changing details (ids, timings, element references). Normalization rules will improve over time.

## Decision
The client sends **raw** exception type, message and stack trace. The API normalizes the message (ids, numbers,
quoted strings removed), takes the top application stack frame without its line number, and stores
`SHA-256(type, normalized message, top frame)` as a `failure_signature`. Raw fields are kept on `test_execution`.
Rules are in api-contract.md §4.

## Consequences
- ➕ Rule changes are deployed once (server), not to every test project.
- ➕ History can be **re-fingerprinted** from raw data after a rule change.
- ➕ Rule-based and explainable: you can always say why two failures were grouped.
- ➖ Raw traces use storage, limited by 8 KB truncation.
- ➖ Rules may under-merge (too specific) or over-merge (too generic). Unit tests pin expected groupings.

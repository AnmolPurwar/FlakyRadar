# FlakyRadar: API contract (v1)

Base URL: `http://localhost:8085/api/v1` locally, and the Render URL when hosted.

Conventions:
- JSON, `camelCase` fields, UTF-8.
- Timestamps are ISO-8601 in UTC, e.g. `2026-12-18T02:00:00Z`.
- Errors use **RFC 9457** `application/problem+json`.
- Paging: `page` (0-based) and `size` (default 20, max 100).
- `window` = number of most recent **CI runs** per test used for metrics (default 30, min 2, max 200). For
  failure clusters and the overview's `runsInWindow`, it's the latest N CI runs of the whole suite.
- Invalid query parameters (out-of-range numbers, unknown `classification` or `sort`) → `400` problem+json.
- Paged responses: `{ "page", "size", "totalElements", "items": [...] }`.

## 1. Authentication

| Endpoint group | Auth |
|---|---|
| `POST /runs` | Header `X-API-Key: <key>`. The key comes from the environment variable `FLAKYRADAR_API_KEY`, set in CI as a GitHub secret. Compared in constant time. |
| All `GET` endpoints | None. They serve read-only demo data to the dashboard. |

**CORS:** browsers may call `GET`/`HEAD` on `/api/**` from the origins in `flakyradar.cors.allowed-origins`
(env `FLAKYRADAR_CORS_ALLOWED_ORIGINS`, comma-separated; default `https://anmolpurwar.github.io` and
`http://localhost:5173`). Other origins, and any cross-origin `POST`, get `403`. Preflights are cacheable for 1 hour.

## 2. `POST /runs`: ingest one run

One request per suite run, sent by `flakyradar-client` at the end of the suite.

### Request

```json
{
  "runUuid": "7f3c2a9e-4b1d-4c8e-9a51-0d2f6b7e8c13",
  "ciRunId": "12345678",
  "trigger": "nightly",
  "gitSha": "2af9a59",
  "branch": "main",
  "environment": "saucedemo",
  "browser": "chrome",
  "parallelThreads": 4,
  "maxRetries": 2,
  "startedAt": "2026-12-18T02:00:00Z",
  "finishedAt": "2026-12-18T02:06:41Z",
  "executions": [
    {
      "className": "io.github.anmolpurwar.flakyradar.e2e.CheckoutTest",
      "methodName": "completeOrder",
      "parameters": [],
      "synthetic": false,
      "attemptNumber": 1,
      "status": "FAILED",
      "startedAt": "2026-12-18T02:01:10Z",
      "durationMs": 15234,
      "threadName": "TestNG-3",
      "exceptionType": "org.openqa.selenium.TimeoutException",
      "message": "Expected condition failed: waiting for visibility of By.id: finish (tried for 10 second(s) with 500 milliseconds interval)",
      "stackTrace": "org.openqa.selenium.TimeoutException: Expected condition failed: ...\n\tat io.github.anmolpurwar.flakyradar.e2e.pages.CheckoutPage.finish(CheckoutPage.java:42)\n\t..."
    },
    {
      "className": "io.github.anmolpurwar.flakyradar.e2e.CheckoutTest",
      "methodName": "completeOrder",
      "parameters": [],
      "synthetic": false,
      "attemptNumber": 2,
      "status": "PASSED",
      "startedAt": "2026-12-18T02:01:26Z",
      "durationMs": 4120,
      "threadName": "TestNG-3"
    }
  ]
}
```

### Validation rules (→ `400`)

| Field | Rule |
|---|---|
| `runUuid` | required, valid UUID |
| `trigger` | required, one of `push`, `nightly`, `manual`, `local` |
| `startedAt` | required; `finishedAt`, if present, must be ≥ `startedAt` |
| `parallelThreads` / `maxRetries` | ≥ 1 / ≥ 0 if present |
| `executions` | required, 1–5000 items |
| `executions[].className`, `methodName` | required, non-blank |
| `executions[].parameters` | array of strings (the client calls `String.valueOf` on each argument); may be empty |
| `executions[].attemptNumber` | ≥ 1; `(className, methodName, parameters, attemptNumber)` must be unique within the batch |
| `executions[].status` | `PASSED`, `FAILED` or `SKIPPED` |
| `executions[].durationMs` | ≥ 0 |
| `executions[].exceptionType` | required when `status = FAILED` |
| Body size | ≤ 5 MB (→ `413` if larger) |

### Responses

| Status | Body | When |
|---|---|---|
| `201 Created` | `{ "runId": 42, "runUuid": "7f3c…", "executionsStored": 2 }` + `Location: /api/v1/runs/7f3c…` | New run stored |
| `200 OK` | same as 201 | **Replay**: `runUuid` exists and the request hash matches, so nothing changes |
| `400 Bad Request` | problem+json with `errors: [{ "field": "...", "message": "..." }]` | Validation failed |
| `401 Unauthorized` | problem+json | Missing or wrong `X-API-Key` |
| `409 Conflict` | problem+json, `"detail": "runUuid already exists with a different payload"` | `runUuid` exists but the request hash differs |
| `413 Payload Too Large` | problem+json | Body > 5 MB |

Example `400`:

```json
{
  "type": "https://flakyradar.dev/problems/validation",
  "title": "Invalid run payload",
  "status": 400,
  "detail": "2 fields are invalid",
  "errors": [
    { "field": "executions[3].attemptNumber", "message": "must be greater than or equal to 1" },
    { "field": "trigger", "message": "must be one of push, nightly, manual, local" }
  ]
}
```

### Idempotency ([ADR-0009](adr/0009-idempotent-ingest-with-request-hash.md))

1. The server computes `requestHash = SHA-256(raw request body bytes)`.
2. If `runUuid` exists: equal hash → `200` with the stored result; different hash → `409`.
3. Otherwise everything is inserted in **one transaction**. If a concurrent request inserts the same `runUuid` first,
   the `UNIQUE` constraint fails; the transaction rolls back and step 2 is applied.
4. **Client obligation:** serialize the batch once and resend the *identical bytes* on retry.

## 3. Read endpoints

### `GET /overview?window=30`

```json
{
  "window": 30,
  "generatedAt": "2026-12-18T09:00:00Z",
  "runsInWindow": 30,
  "tests": { "total": 24, "stable": 18, "flaky": 3, "broken": 1, "insufficientData": 2 },
  "overallFlakeRate": 0.041,
  "retryCostMs": 2832000,
  "topClusters": [
    { "signatureId": 7, "category": "TIMEOUT", "exceptionType": "org.openqa.selenium.TimeoutException",
      "normalizedMessage": "expected condition failed: waiting for visibility of by.id: <STR> (tried for <N> second(s)...)",
      "attempts": 19, "testsAffected": 3, "lastSeenAt": "2026-12-18T02:01:10Z" }
  ]
}
```
Synthetic tests are excluded from every number here.

### `GET /tests?classification=FLAKY&window=30&includeSynthetic=false&sort=wilson&page=0&size=20`

`classification` (optional): `STABLE | FLAKY | BROKEN | INSUFFICIENT_DATA`. `sort`: `wilson` (default), `flakeRate`, `retryCost`, `name`.

```json
{
  "page": 0, "size": 20, "totalElements": 3,
  "items": [
    {
      "testId": 11,
      "className": "io.github.anmolpurwar.flakyradar.e2e.CheckoutTest",
      "methodName": "completeOrder",
      "parameters": null,
      "synthetic": false,
      "classification": "FLAKY",
      "runs": 30,
      "flakeRate": 0.133, "flakeRateWilsonLower": 0.053,
      "hardFailureRate": 0.0,
      "flipRate": 0.0,
      "retryCostMs": 61200,
      "lastRunAt": "2026-12-18T02:01:26Z"
    }
  ]
}
```

### `GET /tests/{testId}?window=30`

Same metrics as above, plus the run-by-run history (newest first):

```json
{
  "test": { "testId": 11, "className": "...", "methodName": "completeOrder", "classification": "FLAKY", "...": "..." },
  "history": [
    { "runUuid": "7f3c…", "runStartedAt": "2026-12-18T02:00:00Z", "trigger": "nightly", "gitSha": "2af9a59",
      "finalStatus": "PASSED",
      "attempts": [
        { "attemptNumber": 1, "status": "FAILED", "durationMs": 15234, "category": "TIMEOUT", "signatureId": 7 },
        { "attemptNumber": 2, "status": "PASSED", "durationMs": 4120 }
      ] }
  ]
}
```
`history` holds exactly the runs the metrics counted (CI runs, final status not `SKIPPED`), newest first.
Synthetic tests can be fetched by id. `404` if the test doesn't exist.

### `GET /failures/clusters?window=30&includeSynthetic=false&limit=50`

The list of signatures seen in the window, sorted by `attempts` desc, with the same fields as `overview.topClusters` plus
`tests: [{ testId, className, methodName, attempts }]`.

### `GET /runs?page=0&size=20` and `GET /runs/{runUuid}`

Run metadata plus counts: `{ runUuid, trigger, gitSha, branch, startedAt, finishedAt, tests, passed, failed, skipped, flakyPassed, attempts }`.
The list is newest first and includes local runs (it's a log, not a metric).
`404` for an unknown `runUuid`.

## 4. Server-side processing during ingest ([ADR-0003](adr/0003-server-side-fingerprinting.md))

| Derived field | Rule |
|---|---|
| `parameters_hash` | `''` if there are no parameters; otherwise SHA-256 of the parameters joined with `\u001F` (unit separator) |
| `normalized_message` | Lower-case the message, then replace UUIDs and hex ids → `<ID>`, quoted strings → `<STR>`, numbers → `<N>`, collapse whitespace, and keep the first 500 chars. Selenium's appended "Build info / System info / Driver info" block is removed first. |
| `top_app_frame` | First stack frame whose class starts with a configured app package (`flakyradar.fingerprint.app-packages`, default `io.github.anmolpurwar.flakyradar.e2e`), without the line number |
| `fingerprint` | SHA-256 of `exception_type + "\n" + normalized_message + "\n" + top_app_frame` |
| `category` | `TimeoutException` → `TIMEOUT`; `StaleElementReferenceException` → `STALE_ELEMENT`; `NoSuchElementException` → `NO_SUCH_ELEMENT`; `AssertionError` → `ASSERTION`; `SessionNotCreatedException`, `UnreachableBrowserException`, `NoSuchSessionException`, connection errors → `INFRASTRUCTURE`; anything else → `OTHER`. Decided from the exception's class **name** (the server never loads test classes), so a custom subclass is `OTHER` unless its name ends in `TimeoutException` |
| `stack_trace` | Truncated to 8 KB (8192 UTF-8 bytes, cut at a line boundary) with `stack_trace_truncated = true` |

Line numbers are excluded from the fingerprint so that a small edit in the page object doesn't split one cluster in two.

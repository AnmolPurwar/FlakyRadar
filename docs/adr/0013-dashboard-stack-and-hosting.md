# ADR-0013: Dashboard stack and hosting (React SPA on GitHub Pages, reading the API cross-origin)

- Status: Accepted
- Date: 2026-12-27

## Context
Phase 7 needs three read-only pages (overview, test list, test detail) over the analytics API from Phase 6. The
dashboard has to cost nothing to host, survive the free-tier API sleeping (about a minute to wake, ADR-0011), and
be easy to test without a real backend. GitHub Pages already hosts the Allure report (ADR-0008).

## Decision
- **Stack:** Vite + React 19 + TypeScript (strict). TanStack Query for fetching and caching (it handles loading,
  error, retry, and keeps the previous page while the next loads). React Router. No UI or chart library: the three
  charts (segmented bar, meter list, attempt timeline) are plain HTML/CSS, which keeps the bundle at about 97 kB gzip.
- **Hosting:** a static build on **GitHub Pages**, published by the e2e workflow. The dashboard is at the site
  root and the Allure report moves to `/allure/`. One Pages site per repo, so both go in one artifact.
- **Hash routes** (`#/tests/12`): Pages serves files only, so a deep link like `/tests/12` would 404 on refresh.
- **API address at build time** (`VITE_API_URL` ← the `FLAKYRADAR_API_URL` secret). A build without it shows
  "Not connected to an API yet" instead of failing or calling the wrong host.
- **CORS on the API:** `GET`/`HEAD` on `/api/**`, only from `flakyradar.cors.allowed-origins` (default:
  `https://anmolpurwar.github.io` and the Vite dev server). Ingest stays server-to-server: a browser preflight for
  `POST` is refused.
- **Cold start is a UI state:** after 3 s of loading the page says the API is waking up; network/5xx errors are
  retried twice by the query layer, 4xx never.
- **Tests:** Vitest + Testing Library render the real app; **MSW** fakes the API at the network level, so the real
  fetch client, hooks and pages all run. Unmocked requests fail the test. Each page has data, empty and error
  tests; CI runs lint, tests and the production build.

## Alternatives considered
- **Next.js / server rendering:** needs a running server; Pages can't host it, and there is nothing to render on a
  server for three read-only pages.
- **A chart library (Recharts, Chart.js):** about 100 kB+ for three simple charts, and harder to make accessible
  (each run column here has a full text label and a table view).
- **Serving the dashboard from the Spring Boot app:** same origin (no CORS) but couples UI deploys to the API and
  puts the dashboard to sleep with the API, so even the "waking up" message couldn't render.
- **Browser-history routing with a 404.html redirect hack:** works on Pages, but hash routes do the same with no
  trick to explain.

## Consequences
- ➕ Zero hosting cost; the dashboard loads instantly even while the API sleeps, and explains the wait.
- ➕ UI tests need no backend and run in about 8 s.
- ➖ Hash URLs are less pretty. Acceptable for a demo dashboard.
- ➖ The API address is baked into the build: changing it means re-running the workflow.
- ➖ Allure's URL moved from the site root to `/allure/`.

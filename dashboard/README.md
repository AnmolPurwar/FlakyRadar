# FlakyRadar dashboard

Three read-only pages over the [analytics API](../docs/api-contract.md#3-read-endpoints):

| Page | Route | Shows |
|---|---|---|
| Overview | `#/` | Overall flake rate, flaky/broken counts, time lost to retries, tests by class, top failure causes |
| Tests | `#/tests` | Every test with its class and metrics, ranked by the Wilson lower bound. Filters live in the URL |
| Test detail | `#/tests/:id` | Metrics plus an attempt timeline: one column per run, retries stacked upwards |

Stack and hosting decisions: [ADR-0013](../docs/adr/0013-dashboard-stack-and-hosting.md).

## Run locally

Needs Node 22+ and the API on http://localhost:8085 (see the main [README](../README.md#build-and-run)). The dev
server proxies `/api` to it, so no CORS or API address setup is needed.

```powershell
cd dashboard
npm ci            # exact versions from package-lock.json
npm run dev       # http://localhost:5173
```

An empty database shows the "No CI runs yet" state. For realistic data, load the demo history into a **local**
database: `psql -U flakyradar -d flakyradar -f scripts/demo-data.sql` (it wipes the analytics tables first).

## Check

```powershell
npm run lint      # oxlint
npm test          # Vitest + Testing Library, with the API faked by MSW
npm run build     # type-check (tsc) + production build into dist/
```

The tests render the whole app at a route and fake the API at the network level, so the real fetch client, query
hooks and pages all run. Each page is tested in its data, empty and error states (plus the API cold-start
message). A request without a fake handler fails the test.

## Production build

`VITE_API_URL` is read at build time (CI sets it from the `FLAKYRADAR_API_URL` secret). Without it the build shows
"Not connected to an API yet". The e2e workflow publishes `dist/` to the root of GitHub Pages, with the Allure
report under `/allure/`.

## Layout

```
src/
  api/          types matching the API contract, fetch client, TanStack Query hooks
  components/   layout, badges, loading/empty/error states, stat tile, the three charts
  pages/        Overview, Tests, TestDetail (+ their tests)
  test/         MSW server, fixtures, render helper
  styles.css    all styling; light and dark colours are CSS variables
```

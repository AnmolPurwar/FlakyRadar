# Deployment: hosted API (Render) + database (Neon) + nightly runs

Everything runs on free tiers (ADR-0011). One-time setup takes about 20 minutes. No secret ever goes into git:
the database password lives only in Render, and the API key only in Render and GitHub secrets.

```mermaid
flowchart LR
    GH["GitHub Actions<br/>nightly.yml (02:17 UTC)"] -- "POST /api/v1/runs<br/>X-API-Key" --> R["Render<br/>flakyradar-api (Docker)"]
    R -- "JDBC + TLS" --> N[("Neon<br/>PostgreSQL 16")]
```

## 1. Database: Neon

1. Sign up at <https://neon.com> (GitHub login is fine).
2. Create a project: name `flakyradar`, **PostgreSQL 16**, region **AWS US East 1 (N. Virginia)**.
   That's the same region as the API in `render.yaml`.
3. Open **Connect**. Keep the default database (`neondb`) and role (`neondb_owner`), and **turn connection pooling
   off**. The pooled endpoint runs PgBouncer in transaction mode, which breaks Flyway's migration lock. The API has
   its own small pool (5 connections).
4. Note three values:
   - **host**: looks like `ep-xxxx-xxxx.us-east-1.aws.neon.tech` (no `-pooler` in it)
   - **user**: `neondb_owner`
   - **password**

   The JDBC URL is then `jdbc:postgresql://<host>/neondb?sslmode=require`.

Flyway creates the tables when the API first starts; there is nothing to run by hand.

## 2. API: Render

1. Sign up at <https://render.com> with GitHub and allow access to the `FlakyRadar` repository.
2. **New → Blueprint**, pick the `FlakyRadar` repository. Render reads [`render.yaml`](../render.yaml) and asks for:
   - `SPRING_DATASOURCE_URL`: the JDBC URL from step 1.4
   - `SPRING_DATASOURCE_USERNAME`: `neondb_owner`
   - `SPRING_DATASOURCE_PASSWORD`: the Neon password
3. Apply. The first build takes several minutes (Maven downloads everything once). Then open
   `https://<your-service>.onrender.com/actuator/health` and expect `{"status":"UP"...}`.
4. In the service's **Environment** tab, reveal and copy `FLAKYRADAR_API_KEY` (Render generated it).

Later deploys happen automatically when a commit that touches the API passes CI (`autoDeployTrigger: checksPass`).

## 3. GitHub secrets

In PowerShell (each command asks you to paste the value; it isn't shown or saved in history):

```powershell
& "C:\Program Files\GitHub CLI\gh.exe" secret set FLAKYRADAR_API_URL --repo AnmolPurwar/FlakyRadar
# paste: https://<your-service>.onrender.com   (no trailing slash)

& "C:\Program Files\GitHub CLI\gh.exe" secret set FLAKYRADAR_API_KEY --repo AnmolPurwar/FlakyRadar
# paste: the key copied from Render
```

The same `FLAKYRADAR_API_URL` secret is used when CI builds the dashboard: after setting it, re-run the e2e
workflow on `main` (or push) so the published dashboard points at the API. Until then the site says
"Not connected to an API yet". If you host the dashboard somewhere else, add its origin on Render as
`FLAKYRADAR_CORS_ALLOWED_ORIGINS` (comma-separated, replaces the defaults).

## 4. First run

```powershell
& "C:\Program Files\GitHub CLI\gh.exe" workflow run nightly.yml --repo AnmolPurwar/FlakyRadar
```

The run's summary page shows `Nightly run stored: … tests, … attempts`. From then on it runs every night by itself.

## How the free tiers shape the design

| Limit | Effect | How it's handled |
|---|---|---|
| Render free service sleeps after 15 idle min; waking takes about 1 min | The first request of the night is slow | The nightly workflow wakes the API (polls `/actuator/health`) **before** running tests |
| Render free: 0.1 CPU, 512 MB | Spring Boot starts slowly | JVM tuned in the Dockerfile (C1-only JIT, SerialGC, heap = 75% of the limit); CI runs the image with these exact limits |
| Neon free compute sleeps after 5 idle min | First DB connection is slower | Covered by the same wake-up; Hikari waits up to 30 s for a connection |
| GitHub pauses scheduled workflows after 60 days without repo activity | Nightly data stops | Re-enable in the Actions tab, or push any commit |
| API down during a run | The POST fails after retries | The client always writes the JSON file first; it's uploaded as an artifact (30 days) and can be re-sent: identical bytes are idempotent |

To re-send a saved run file (for example after an outage):

```bash
curl -H "Content-Type: application/json" -H "X-API-Key: $FLAKYRADAR_API_KEY" \
     --data-binary @run-….json "$FLAKYRADAR_API_URL/api/v1/runs"     # 201 new, 200 already stored
```

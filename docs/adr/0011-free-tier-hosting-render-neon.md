# ADR-0011: Free-tier hosting on Render (API) and Neon (PostgreSQL)

- Status: Accepted
- Date: 2026-12-27

## Context
The nightly CI runs need an always-reachable API and database so history builds up without the laptop being on.
It's a portfolio project, so it must cost nothing. Constraints checked on 2026-12-27:
- **Render free web service:** 0.1 CPU and 512 MB RAM. It sleeps after 15 idle minutes and takes about 1 minute to
  wake. 750 instance hours a month. It deploys from a Dockerfile.
- **Neon free plan:** 1 GB storage per project, 100 compute-hours a month, and the compute sleeps after 5 idle minutes.

The nightly run sends about 16 tests × at most 3 attempts. That's a few kilobytes a night, far below the storage limit.

## Decision
- The API runs on **Render** as a Docker web service, defined in `render.yaml` (Blueprint, infrastructure as code).
  It deploys automatically only after CI passes (`autoDeployTrigger: checksPass`), and only when API files change.
- The database is **Neon** PostgreSQL 16 in the same AWS region (us-east-1). The API connects directly, not through
  Neon's PgBouncer pooler, because transaction pooling breaks Flyway's session-level lock.
- Secrets live only in Render (database credentials; the API key is generated there) and in GitHub secrets (API
  URL and key).
- The **nightly workflow wakes the API** before running tests, and checks afterwards that the run is readable back
  through `GET /api/v1/runs/{runUuid}`.
- CI builds the image and runs it with `--cpus 0.1 --memory 512m` on every push, so free-tier startup problems show
  up before deployment.

## Consequences
- ➕ Zero cost; deployment is reproducible from the repo (Dockerfile + `render.yaml`); secrets stay out of git.
- ➕ It shows container, IaC and deployment-pipeline skills on top of test automation.
- ➖ Cold starts: the first request after idle time is slow. That's acceptable for a nightly batch job, and handled
  by the wake-up step. A dashboard visitor may also wait about a minute on the first load.
- ➖ Free tiers can change. Everything is standard Docker + PostgreSQL, so moving to another host (Fly.io, Railway,
  a VPS) is a configuration change, not a code change.
- ➖ Two external accounts must be set up by hand once (docs/deployment.md).

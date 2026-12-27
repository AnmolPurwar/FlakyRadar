import { Link } from 'react-router'
import { useOverview } from '../api/hooks'
import { ClassSplitBar } from '../components/ClassSplitBar'
import { ClusterList } from '../components/ClusterList'
import { EmptyState, QueryState } from '../components/QueryState'
import { StatTile } from '../components/StatTile'
import { count, dateTime, duration, percent } from '../components/format'

export const DEFAULT_WINDOW = 30

export function OverviewPage() {
  const query = useOverview(DEFAULT_WINDOW)
  return (
    <>
      <div>
        <h1>Suite health</h1>
        <p className="subtitle">
          Each test's latest {DEFAULT_WINDOW} CI runs. Synthetic ground-truth tests are excluded.
        </p>
      </div>
      <QueryState
        query={query}
        isEmpty={(o) => o.runsInWindow === 0 || o.tests.total === 0}
        empty={
          <div className="card">
            <EmptyState title="No CI runs yet">
              Metrics appear after the first CI run is ingested. The nightly workflow runs at 02:17 UTC.
            </EmptyState>
          </div>
        }
      >
        {(o) => (
          <>
            <section className="kpis" aria-label="Key numbers">
              <StatTile
                hero
                label="Overall flake rate"
                value={percent(o.overallFlakeRate)}
                note="of test runs passed only after a retry"
              />
              <StatTile label="Flaky tests" value={count(o.tests.flaky)} note={`of ${o.tests.total} tests`} />
              <StatTile label="Broken tests" value={count(o.tests.broken)} note="latest 5 runs all failed" />
              <StatTile label="Time lost to retries" value={duration(o.retryCostMs)} note="failed attempts that were retried" />
              <StatTile label="CI runs analysed" value={count(o.runsInWindow)} note={`updated ${dateTime(o.generatedAt)}`} />
            </section>

            <section className="card" aria-labelledby="classes">
              <h2 id="classes">Tests by class</h2>
              <p className="subtitle">
                <Link to="/tests?classification=FLAKY">See the flaky tests</Link>
              </p>
              <ClassSplitBar tests={o.tests} />
            </section>

            <section className="card" aria-labelledby="clusters">
              <h2 id="clusters">Top failure causes</h2>
              <p className="subtitle">
                Failed attempts grouped by fingerprint (exception, normalized message, first app frame).
              </p>
              {o.topClusters.length === 0 ? (
                <EmptyState title="No failures in this window" />
              ) : (
                <ClusterList clusters={o.topClusters} />
              )}
            </section>
          </>
        )}
      </QueryState>
    </>
  )
}

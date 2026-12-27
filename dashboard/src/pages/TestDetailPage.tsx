import { Link, useParams } from 'react-router'
import { useTestDetail } from '../api/hooks'
import { AttemptTimeline } from '../components/AttemptTimeline'
import { EmptyState, QueryState } from '../components/QueryState'
import { StatTile } from '../components/StatTile'
import { ClassificationBadge } from '../components/StatusBadge'
import { dateTime, duration, percent, simpleClassName } from '../components/format'
import { DEFAULT_WINDOW } from './OverviewPage'

export function TestDetailPage() {
  const testId = Number(useParams().testId)
  const query = useTestDetail(testId, DEFAULT_WINDOW)

  if (!Number.isInteger(testId) || testId <= 0) {
    return <EmptyState title="Not found">That isn't a valid test id.</EmptyState>
  }

  return (
    <>
      <p style={{ margin: 0 }}>
        <Link to="/tests">← All tests</Link>
      </p>
      <QueryState query={query}>
        {({ test, window, history }) => (
          <>
            <div>
              <div className="page-title">
                <h1>{test.methodName}</h1>
                <ClassificationBadge value={test.classification} />
                {test.synthetic && <span className="tag">synthetic</span>}
              </div>
              <p className="subtitle">
                {simpleClassName(test.className)}
                {test.parameters && ` · parameters ${test.parameters}`} · <code>{test.className}</code>
              </p>
            </div>

            <section className="metric-grid" aria-label="Metrics">
              <StatTile label="Flake rate" value={percent(test.flakeRate)} note={`95% lower bound ${percent(test.flakeRateWilsonLower)}`} />
              <StatTile label="Flip rate" value={percent(test.flipRate)} note="final outcome changed between runs" />
              <StatTile label="Hard failure rate" value={percent(test.hardFailureRate)} note="failed even after retries" />
              <StatTile label="Time lost to retries" value={duration(test.retryCostMs)} />
              <StatTile label="Runs counted" value={test.runs} note={`last run ${dateTime(test.lastRunAt)}`} />
            </section>

            <section className="card" aria-labelledby="timeline">
              <h2 id="timeline">Attempt history</h2>
              <p className="subtitle">The latest {window} CI runs this test took part in.</p>
              {history.length === 0 ? (
                <EmptyState title="No CI runs counted yet">Local runs and skipped runs aren't counted.</EmptyState>
              ) : (
                <AttemptTimeline history={history} />
              )}
            </section>
          </>
        )}
      </QueryState>
    </>
  )
}

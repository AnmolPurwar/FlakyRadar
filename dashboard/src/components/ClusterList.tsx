import { Link } from 'react-router'
import type { Cluster } from '../api/types'
import { count, dateTime, simpleClassName } from './format'

/**
 * Top failure signatures as a ranked meter list: name, figure and one bar per row, all bars on one scale
 * (the largest cluster fills the track). One hue: the rows differ in size, not in kind.
 */
export function ClusterList({ clusters }: { clusters: Cluster[] }) {
  const max = Math.max(...clusters.map((c) => c.attempts))
  return (
    <ol className="meters">
      {clusters.map((cluster) => (
        <li key={cluster.signatureId}>
          <div className="meter-head">
            <span className="meter-name">
              <strong>{cluster.category}</strong> <code>{simpleClassName(cluster.exceptionType)}</code>
            </span>
            <span className="meter-value">
              {count(cluster.attempts)} failed attempt{cluster.attempts === 1 ? '' : 's'}
            </span>
          </div>
          <div className="meter-track" aria-hidden="true">
            <div className="meter-fill" style={{ width: `${(cluster.attempts / max) * 100}%` }} />
          </div>
          {cluster.normalizedMessage && <div className="meter-sub">{cluster.normalizedMessage}</div>}
          <div className="meter-sub">
            {cluster.testsAffected} test{cluster.testsAffected === 1 ? '' : 's'}:{' '}
            {cluster.tests.map((t, i) => (
              <span key={t.testId}>
                {i > 0 && ', '}
                <Link to={`/tests/${t.testId}`}>{t.methodName}</Link>
              </span>
            ))}
            {' · last seen '}
            {dateTime(cluster.lastSeenAt)}
          </div>
        </li>
      ))}
    </ol>
  )
}

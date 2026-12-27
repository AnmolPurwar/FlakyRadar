import { Link, useSearchParams } from 'react-router'
import { useTests, type TestFilters } from '../api/hooks'
import type { Classification, TestMetrics, TestSort } from '../api/types'
import { EmptyState, QueryState } from '../components/QueryState'
import { ClassificationBadge } from '../components/StatusBadge'
import { CLASSIFICATION_ORDER, classificationLabel } from '../components/status'
import { dateTime, duration, percent, simpleClassName } from '../components/format'
import { DEFAULT_WINDOW } from './OverviewPage'

const PAGE_SIZE = 20

const SORTS: { value: TestSort; label: string }[] = [
  { value: 'wilson', label: 'Most likely flaky (Wilson)' },
  { value: 'flakeRate', label: 'Flake rate' },
  { value: 'retryCost', label: 'Time lost to retries' },
  { value: 'name', label: 'Name' },
]

/** Filters live in the URL, so a filtered view can be bookmarked and shared. */
function useFilters(): [TestFilters, (changes: Record<string, string | null>) => void] {
  const [params, setParams] = useSearchParams()
  const classification = params.get('classification')
  const sort = params.get('sort')
  const filters: TestFilters = {
    classification: CLASSIFICATION_ORDER.includes(classification as Classification)
      ? (classification as Classification)
      : null,
    sort: SORTS.some((s) => s.value === sort) ? (sort as TestSort) : 'wilson',
    includeSynthetic: params.get('synthetic') === 'true',
    page: Math.max(0, Number(params.get('page')) || 0),
    size: PAGE_SIZE,
    window: DEFAULT_WINDOW,
  }
  const update = (changes: Record<string, string | null>) => {
    const next = new URLSearchParams(params)
    for (const [key, value] of Object.entries(changes)) {
      if (value === null) next.delete(key)
      else next.set(key, value)
    }
    if (!('page' in changes)) next.delete('page') // a new filter starts at page 1
    setParams(next)
  }
  return [filters, update]
}

export function TestsPage() {
  const [filters, update] = useFilters()
  const query = useTests(filters)

  return (
    <>
      <div>
        <h1>Tests</h1>
        <p className="subtitle">
          Ranked by the 95% Wilson lower bound of the flake rate: a test needs both a high rate and enough runs to
          rank high.
        </p>
      </div>
      <section className="card">
        <div className="filters" role="group" aria-label="Filters">
          <div className="segmented" role="group" aria-label="Class">
            <button type="button" aria-pressed={filters.classification === null} onClick={() => update({ classification: null })}>
              All
            </button>
            {CLASSIFICATION_ORDER.map((c) => (
              <button key={c} type="button" aria-pressed={filters.classification === c} onClick={() => update({ classification: c })}>
                {classificationLabel(c)}
              </button>
            ))}
          </div>
          <label>
            Sort by
            <select value={filters.sort} onChange={(e) => update({ sort: e.target.value })}>
              {SORTS.map((s) => (
                <option key={s.value} value={s.value}>
                  {s.label}
                </option>
              ))}
            </select>
          </label>
          <label>
            <input
              type="checkbox"
              checked={filters.includeSynthetic}
              onChange={(e) => update({ synthetic: e.target.checked ? 'true' : null })}
            />
            Show synthetic tests
          </label>
        </div>

        <QueryState
          query={query}
          isEmpty={(page) => page.items.length === 0}
          empty={
            <EmptyState
              title={filters.classification ? `No ${classificationLabel(filters.classification).toLowerCase()} tests` : 'No tests yet'}
            >
              {filters.classification ? 'Nothing in this class right now.' : 'Tests appear after the first CI run.'}
            </EmptyState>
          }
        >
          {(page) => (
            <>
              <TestTable tests={page.items} />
              <div className="pager">
                <span className="muted">
                  {page.page * page.size + 1}–{page.page * page.size + page.items.length} of {page.totalElements}
                </span>
                <button type="button" disabled={page.page === 0} onClick={() => update({ page: String(page.page - 1) })}>
                  Previous
                </button>
                <button
                  type="button"
                  disabled={(page.page + 1) * page.size >= page.totalElements}
                  onClick={() => update({ page: String(page.page + 1) })}
                >
                  Next
                </button>
              </div>
            </>
          )}
        </QueryState>
      </section>
    </>
  )
}

function TestTable({ tests }: { tests: TestMetrics[] }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Test</th>
            <th>Class</th>
            <th className="num">Flake rate</th>
            <th className="num" title="95% Wilson lower bound of the flake rate">Wilson</th>
            <th className="num">Flip rate</th>
            <th className="num">Hard fails</th>
            <th className="num">Retry time</th>
            <th className="num">Runs</th>
            <th>Last run</th>
          </tr>
        </thead>
        <tbody>
          {tests.map((t) => (
            <tr key={t.testId}>
              <td>
                <Link to={`/tests/${t.testId}`} className="test-name">
                  {t.methodName}
                </Link>
                {t.parameters && <span className="muted"> {t.parameters}</span>}
                {t.synthetic && <span className="tag">synthetic</span>}
                <div className="test-class">{simpleClassName(t.className)}</div>
              </td>
              <td>
                <ClassificationBadge value={t.classification} />
              </td>
              <td className="num">{percent(t.flakeRate)}</td>
              <td className="num">{percent(t.flakeRateWilsonLower)}</td>
              <td className="num">{percent(t.flipRate)}</td>
              <td className="num">{percent(t.hardFailureRate)}</td>
              <td className="num">{duration(t.retryCostMs)}</td>
              <td className="num">{t.runs}</td>
              <td className="muted">{dateTime(t.lastRunAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

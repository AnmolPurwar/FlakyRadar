import { useState } from 'react'
import type { HistoryRun } from '../api/types'
import { StatusBadge } from './StatusBadge'
import { ATTEMPT } from './status'
import { dateTime, duration, shortSha } from './format'

/**
 * One column per run (oldest left → newest right), one square per attempt stacked bottom-up (attempt 1 at the
 * bottom). A failed-then-passed run is a red square under a green one: flakiness you can see.
 *
 * Accessibility: failed squares also carry a ✕ (not colour alone); each column is keyboard-focusable with a full
 * text label; hover/focus shows a tooltip; the same data is available as a table.
 */
export function AttemptTimeline({ history }: { history: HistoryRun[] }) {
  const runs = [...history].reverse() // API sends newest first
  const [hover, setHover] = useState<{ run: HistoryRun; x: number; y: number } | null>(null)

  const show = (run: HistoryRun, el: HTMLElement) => {
    const box = el.getBoundingClientRect()
    setHover({ run, x: Math.min(box.left, window.innerWidth - 300), y: box.bottom + 8 })
  }

  return (
    <div>
      <div className="timeline" onMouseLeave={() => setHover(null)}>
        {runs.map((run) => (
          <div
            key={run.runUuid}
            className="run-col"
            tabIndex={0}
            role="img"
            aria-label={runLabel(run)}
            onMouseEnter={(e) => show(run, e.currentTarget)}
            onFocus={(e) => show(run, e.currentTarget)}
            onBlur={() => setHover(null)}
          >
            {run.attempts.map((a) => (
              <span key={a.attemptNumber} className={`attempt status-${a.status}`} aria-hidden="true">
                {/* shape as well as colour: green and red look alike to red-green colour-blind readers */}
                {a.status === 'PASSED' ? '' : ATTEMPT[a.status].icon}
              </span>
            ))}
          </div>
        ))}
      </div>
      <div className="timeline-axis" aria-hidden="true">
        <span>{dateTime(runs[0].runStartedAt)}</span>
        <span>{runs.length} runs · newest →</span>
        <span>{dateTime(runs[runs.length - 1].runStartedAt)}</span>
      </div>
      <div className="legend">
        {(['PASSED', 'FAILED', 'SKIPPED'] as const).map((s) => (
          <span key={s} className="legend-item">
            <span className={`swatch status-${s}`} aria-hidden="true" />
            {ATTEMPT[s].label} attempt
          </span>
        ))}
        <span className="legend-item">Each column is one run; retries stack upwards</span>
      </div>

      {hover && <Tooltip run={hover.run} x={hover.x} y={hover.y} />}

      <details>
        <summary>Show as table</summary>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Run started</th>
                <th>Trigger</th>
                <th>Commit</th>
                <th>Final</th>
                <th>Attempts</th>
              </tr>
            </thead>
            <tbody>
              {history.map((run) => (
                <tr key={run.runUuid}>
                  <td>{dateTime(run.runStartedAt)}</td>
                  <td>{run.trigger}</td>
                  <td>
                    <code>{shortSha(run.gitSha)}</code>
                  </td>
                  <td>
                    <StatusBadge value={run.finalStatus} />
                  </td>
                  <td>{attemptsText(run)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </div>
  )
}

function Tooltip({ run, x, y }: { run: HistoryRun; x: number; y: number }) {
  return (
    <div className="tooltip" style={{ left: x, top: y }} role="tooltip">
      <strong>{dateTime(run.runStartedAt)}</strong> · {run.trigger} · <code>{shortSha(run.gitSha)}</code>
      <ul>
        {run.attempts.map((a) => (
          <li key={a.attemptNumber}>
            Attempt {a.attemptNumber}: {ATTEMPT[a.status].label} in {duration(a.durationMs)}
            {a.category ? ` (${a.category})` : ''}
          </li>
        ))}
      </ul>
    </div>
  )
}

function attemptsText(run: HistoryRun): string {
  return run.attempts
    .map((a) => `${ATTEMPT[a.status].label}${a.category ? ` (${a.category})` : ''}`)
    .join(' → ')
}

function runLabel(run: HistoryRun): string {
  return `Run ${dateTime(run.runStartedAt)}, ${run.trigger}: ${attemptsText(run)}`
}

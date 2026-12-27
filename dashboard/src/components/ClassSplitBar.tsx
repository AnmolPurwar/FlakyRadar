import type { Classification, Overview } from '../api/types'
import { CLASSIFICATION, CLASSIFICATION_ORDER, classificationLabel } from './status'

/**
 * How the suite's tests split across classes: one tall segmented bar (one whole, 4 parts, read at a glance)
 * plus a legend that names the parts in bar order. Each part's count is printed on it when it fits, and every
 * part has an accessible name, so nothing depends on colour.
 */
export function ClassSplitBar({ tests }: { tests: Overview['tests'] }) {
  const counts: Record<Classification, number> = {
    BROKEN: tests.broken,
    FLAKY: tests.flaky,
    STABLE: tests.stable,
    INSUFFICIENT_DATA: tests.insufficientData,
  }
  const parts = CLASSIFICATION_ORDER.filter((c) => counts[c] > 0)
  return (
    <figure style={{ margin: 0 }}>
      <div className="segbar" role="img" aria-label={parts.map((c) => `${classificationLabel(c)}: ${counts[c]}`).join(', ')}>
        {parts.map((c) => {
          const share = counts[c] / tests.total
          return (
            <div
              key={c}
              className={`segbar-part status-${c}`}
              style={{ flexGrow: counts[c], flexBasis: 0 }}
              title={`${classificationLabel(c)}: ${counts[c]} of ${tests.total} tests`}
            >
              {/* icon + count, so the block doesn't rely on colour; a block too narrow prints none (legend has it) */}
              {share >= 0.08 ? `${CLASSIFICATION[c].icon} ${counts[c]}` : null}
            </div>
          )
        })}
      </div>
      <figcaption className="legend">
        {parts.map((c) => (
          <span key={c} className="legend-item">
            <span className={`swatch status-${c}`} aria-hidden="true" />
            {classificationLabel(c)} {counts[c]}
          </span>
        ))}
      </figcaption>
    </figure>
  )
}

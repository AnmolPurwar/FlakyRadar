import type { AttemptStatus, Classification } from '../api/types'
import { ATTEMPT, CLASSIFICATION } from './status'

export function ClassificationBadge({ value }: { value: Classification }) {
  const { icon, label, help } = CLASSIFICATION[value]
  return (
    <span className="badge" title={help}>
      <span className={`badge-icon status-${value}`} aria-hidden="true">
        {icon}
      </span>
      {label}
    </span>
  )
}

export function StatusBadge({ value }: { value: AttemptStatus }) {
  return (
    <span className="badge">
      <span className={`badge-icon status-${value}`} aria-hidden="true">
        {ATTEMPT[value].icon}
      </span>
      {ATTEMPT[value].label}
    </span>
  )
}

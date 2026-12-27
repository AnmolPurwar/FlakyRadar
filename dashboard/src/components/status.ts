import type { AttemptStatus, Classification } from '../api/types'

// Labels and icons for states. A status is never shown by colour alone: every badge has an icon AND a word
// (colour-blind readers, print).

export const CLASSIFICATION: Record<Classification, { icon: string; label: string; help: string }> = {
  STABLE: { icon: '✓', label: 'Stable', help: 'No retries needed and no outcome flips in the window' },
  FLAKY: { icon: '!', label: 'Flaky', help: 'Passes only after a retry, or flips between pass and fail across runs' },
  BROKEN: { icon: '✕', label: 'Broken', help: 'The latest 5 runs all failed: needs a fix, not a retry' },
  INSUFFICIENT_DATA: { icon: '?', label: 'Not enough data', help: 'Fewer than 10 CI runs so far' },
}

// Severity order. It also keeps red and green apart in the class bar: side by side they are nearly identical for
// red-green colour-blind readers (ΔE 4.0 deutan), while this order passes (worst neighbours ΔE 8.9).
export const CLASSIFICATION_ORDER: Classification[] = ['BROKEN', 'FLAKY', 'STABLE', 'INSUFFICIENT_DATA']

export function classificationLabel(c: Classification): string {
  return CLASSIFICATION[c].label
}

export const ATTEMPT: Record<AttemptStatus, { icon: string; label: string }> = {
  PASSED: { icon: '✓', label: 'Passed' },
  FAILED: { icon: '✕', label: 'Failed' },
  SKIPPED: { icon: '–', label: 'Skipped' },
}

// Response shapes of the FlakyRadar read API (docs/api-contract.md §3).

export type Classification = 'STABLE' | 'FLAKY' | 'BROKEN' | 'INSUFFICIENT_DATA'
export type AttemptStatus = 'PASSED' | 'FAILED' | 'SKIPPED'
export type TestSort = 'wilson' | 'flakeRate' | 'retryCost' | 'name'

export interface Page<T> {
  page: number
  size: number
  totalElements: number
  items: T[]
}

export interface TestMetrics {
  testId: number
  className: string
  methodName: string
  parameters: string | null
  synthetic: boolean
  classification: Classification
  runs: number
  flakeRate: number
  flakeRateWilsonLower: number
  hardFailureRate: number
  flipRate: number
  retryCostMs: number
  lastRunAt: string | null
}

export interface Attempt {
  attemptNumber: number
  status: AttemptStatus
  durationMs: number
  category: string | null
  signatureId: number | null
}

export interface HistoryRun {
  runUuid: string
  runStartedAt: string
  trigger: string
  gitSha: string | null
  finalStatus: AttemptStatus
  attempts: Attempt[]
}

export interface TestDetail {
  test: TestMetrics
  window: number
  history: HistoryRun[]
}

export interface ClusterTest {
  testId: number
  className: string
  methodName: string
  attempts: number
}

export interface Cluster {
  signatureId: number
  category: string
  exceptionType: string
  normalizedMessage: string | null
  topAppFrame: string | null
  attempts: number
  testsAffected: number
  lastSeenAt: string
  tests: ClusterTest[]
}

export interface Overview {
  window: number
  generatedAt: string
  runsInWindow: number
  tests: { total: number; stable: number; flaky: number; broken: number; insufficientData: number }
  overallFlakeRate: number
  retryCostMs: number
  topClusters: Cluster[]
}

// Realistic API responses for component tests, shaped exactly like docs/api-contract.md §3.

import type { Overview, Page, TestDetail, TestMetrics } from '../api/types'

export const checkoutTest: TestMetrics = {
  testId: 11,
  className: 'io.github.anmolpurwar.flakyradar.e2e.tests.CheckoutTest',
  methodName: 'completeOrder',
  parameters: null,
  synthetic: false,
  classification: 'FLAKY',
  runs: 30,
  flakeRate: 0.133,
  flakeRateWilsonLower: 0.053,
  hardFailureRate: 0,
  flipRate: 0,
  retryCostMs: 61200,
  lastRunAt: '2026-12-18T02:01:26Z',
}

export const loginTest: TestMetrics = {
  ...checkoutTest,
  testId: 12,
  className: 'io.github.anmolpurwar.flakyradar.e2e.tests.LoginTest',
  methodName: 'validLogin',
  parameters: '[standard_user]',
  classification: 'STABLE',
  flakeRate: 0,
  flakeRateWilsonLower: 0,
  retryCostMs: 0,
}

export function page(items: TestMetrics[], totalElements = items.length, pageNumber = 0): Page<TestMetrics> {
  return { page: pageNumber, size: 20, totalElements, items }
}

export const overview: Overview = {
  window: 30,
  generatedAt: '2026-12-18T09:00:00Z',
  runsInWindow: 30,
  tests: { total: 24, stable: 18, flaky: 3, broken: 1, insufficientData: 2 },
  overallFlakeRate: 0.041,
  retryCostMs: 2_832_000,
  topClusters: [
    {
      signatureId: 7,
      category: 'TIMEOUT',
      exceptionType: 'org.openqa.selenium.TimeoutException',
      normalizedMessage: 'expected condition failed: waiting for visibility of by.id: <STR>',
      topAppFrame: 'io.github.anmolpurwar.flakyradar.e2e.pages.CheckoutPage.finish',
      attempts: 19,
      testsAffected: 2,
      lastSeenAt: '2026-12-18T02:01:10Z',
      tests: [
        { testId: 11, className: checkoutTest.className, methodName: 'completeOrder', attempts: 15 },
        { testId: 13, className: checkoutTest.className, methodName: 'cancelOrder', attempts: 4 },
      ],
    },
  ],
}

export const emptyOverview: Overview = {
  ...overview,
  runsInWindow: 0,
  tests: { total: 0, stable: 0, flaky: 0, broken: 0, insufficientData: 0 },
  overallFlakeRate: 0,
  retryCostMs: 0,
  topClusters: [],
}

export const checkoutDetail: TestDetail = {
  test: checkoutTest,
  window: 30,
  history: [
    {
      runUuid: 'run-3', runStartedAt: '2026-12-18T02:00:00Z', trigger: 'nightly', gitSha: '2af9a59c0e',
      finalStatus: 'PASSED',
      attempts: [
        { attemptNumber: 1, status: 'FAILED', durationMs: 15234, category: 'TIMEOUT', signatureId: 7 },
        { attemptNumber: 2, status: 'PASSED', durationMs: 4120, category: null, signatureId: null },
      ],
    },
    {
      runUuid: 'run-2', runStartedAt: '2026-12-17T02:00:00Z', trigger: 'nightly', gitSha: '1b963d8f00',
      finalStatus: 'PASSED',
      attempts: [{ attemptNumber: 1, status: 'PASSED', durationMs: 3900, category: null, signatureId: null }],
    },
    {
      runUuid: 'run-1', runStartedAt: '2026-12-16T09:30:00Z', trigger: 'push', gitSha: '608cc1a000',
      finalStatus: 'PASSED',
      attempts: [{ attemptNumber: 1, status: 'PASSED', durationMs: 4010, category: null, signatureId: null }],
    },
  ],
}

// Data hooks: one per endpoint. TanStack Query adds caching, loading/error state, and retries.

import { QueryClient, keepPreviousData, useQuery } from '@tanstack/react-query'
import { ApiError, getJson, ApiNotConfiguredError } from './client'
import type { Classification, Overview, Page, TestDetail, TestMetrics, TestSort } from './types'

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        // Data changes once a night: no need to refetch on every focus or remount
        staleTime: 5 * 60_000,
        refetchOnWindowFocus: false,
        // Retry network/5xx errors (e.g. a host still waking up); never retry 4xx, which won't change
        retry: (failureCount, error) =>
          !(error instanceof ApiNotConfiguredError) &&
          !(error instanceof ApiError && error.status >= 400 && error.status < 500) &&
          failureCount < 2,
      },
    },
  })
}

export function useOverview(window: number) {
  return useQuery({
    queryKey: ['overview', window],
    queryFn: ({ signal }) => getJson<Overview>(`/api/v1/overview?window=${window}`, signal),
  })
}

export interface TestFilters {
  classification: Classification | null
  sort: TestSort
  includeSynthetic: boolean
  page: number
  size: number
  window: number
}

export function useTests(filters: TestFilters) {
  const params = new URLSearchParams({
    sort: filters.sort,
    includeSynthetic: String(filters.includeSynthetic),
    page: String(filters.page),
    size: String(filters.size),
    window: String(filters.window),
  })
  if (filters.classification) params.set('classification', filters.classification)
  return useQuery({
    queryKey: ['tests', filters],
    queryFn: ({ signal }) => getJson<Page<TestMetrics>>(`/api/v1/tests?${params}`, signal),
    // keep showing the previous page while the next one loads (no flash of the loading state)
    placeholderData: keepPreviousData,
  })
}

export function useTestDetail(testId: number, window: number) {
  return useQuery({
    queryKey: ['test', testId, window],
    queryFn: ({ signal }) => getJson<TestDetail>(`/api/v1/tests/${testId}?window=${window}`, signal),
    enabled: Number.isInteger(testId) && testId > 0,
  })
}

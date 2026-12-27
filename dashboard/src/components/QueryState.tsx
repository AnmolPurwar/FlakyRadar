import { useEffect, useState, type ReactNode } from 'react'
import type { UseQueryResult } from '@tanstack/react-query'
import { ApiError, ApiNotConfiguredError } from '../api/client'

/** How long a request may take before we explain that the free-tier API is probably waking up. */
export const WAKE_UP_HINT_AFTER_MS = 3000

interface Props<T> {
  query: UseQueryResult<T>
  /** Shown instead of children when the data is loaded but has nothing to show. */
  isEmpty?: (data: T) => boolean
  empty?: ReactNode
  children: (data: T) => ReactNode
}

/**
 * Renders the four states of a query: loading (with a cold-start hint), error (with retry), empty, and data.
 * Every page goes through this, so no page can forget a state.
 */
export function QueryState<T>({ query, isEmpty, empty, children }: Props<T>) {
  if (query.isPending) return <Loading />
  if (query.isError) return <ErrorPanel error={query.error} onRetry={() => void query.refetch()} />
  if (isEmpty?.(query.data)) return <>{empty}</>
  return <>{children(query.data)}</>
}

function Loading() {
  const [slow, setSlow] = useState(false)
  useEffect(() => {
    const timer = setTimeout(() => setSlow(true), WAKE_UP_HINT_AFTER_MS)
    return () => clearTimeout(timer)
  }, [])
  return (
    <div className="state" role="status" aria-live="polite">
      <div className="spinner" aria-hidden="true" />
      {slow ? (
        <>
          <strong>Waking up the API…</strong>
          It runs on a free host that sleeps when idle. The first request can take about a minute.
        </>
      ) : (
        'Loading…'
      )}
    </div>
  )
}

function ErrorPanel({ error, onRetry }: { error: Error; onRetry: () => void }) {
  if (error instanceof ApiNotConfiguredError) {
    return (
      <div className="state" role="alert">
        <strong>Not connected to an API yet</strong>
        {error.message}
      </div>
    )
  }
  const notFound = error instanceof ApiError && error.status === 404
  return (
    <div className="state" role="alert">
      <strong>{notFound ? 'Not found' : 'Something went wrong'}</strong>
      {error.message}
      {!notFound && (
        <div>
          <button type="button" onClick={onRetry}>
            Try again
          </button>
        </div>
      )}
    </div>
  )
}

export function EmptyState({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="state">
      <strong>{title}</strong>
      {children}
    </div>
  )
}

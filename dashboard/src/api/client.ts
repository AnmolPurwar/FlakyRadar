// Thin fetch wrapper for the read API.
//
// Base URL: VITE_API_URL at build time (the hosted API on Render). Empty in development, where Vite proxies /api
// to the local API (vite.config.ts).

const BASE_URL = (import.meta.env.VITE_API_URL ?? '').replace(/\/+$/, '')

/** False for a production build made without VITE_API_URL (the hosted API isn't set up yet). */
export const API_CONFIGURED = !import.meta.env.PROD || BASE_URL !== ''

/** An HTTP error from the API, carrying the RFC 9457 problem details when the API sent them. */
export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

/** The build has no API address: permanent until the site is rebuilt, so never worth retrying. */
export class ApiNotConfiguredError extends ApiError {
  constructor() {
    super(0, 'This copy of the dashboard was built without an API address, so it has no data to show yet.')
    this.name = 'ApiNotConfiguredError'
  }
}

export async function getJson<T>(path: string, signal?: AbortSignal): Promise<T> {
  if (!API_CONFIGURED) throw new ApiNotConfiguredError()
  let response: Response
  try {
    response = await fetch(BASE_URL + path, { signal, headers: { Accept: 'application/json' } })
  } catch (error) {
    if (signal?.aborted) throw error
    throw new ApiError(0, 'Could not reach the FlakyRadar API. It may be down, or your connection is offline.')
  }
  if (!response.ok) {
    throw new ApiError(response.status, await problemMessage(response))
  }
  return (await response.json()) as T
}

async function problemMessage(response: Response): Promise<string> {
  try {
    const problem = (await response.json()) as { title?: string; detail?: string }
    return problem.detail ?? problem.title ?? `HTTP ${response.status}`
  } catch {
    return `HTTP ${response.status}`
  }
}

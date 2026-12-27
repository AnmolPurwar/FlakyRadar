import { HttpResponse, http } from 'msw'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { server } from '../test/server'

// client.ts reads VITE_API_URL once at import, so each test imports a fresh copy after setting the env.
async function loadClient(env: { PROD: boolean; VITE_API_URL?: string }) {
  vi.resetModules()
  vi.stubEnv('PROD', env.PROD)
  vi.stubEnv('VITE_API_URL', env.VITE_API_URL ?? '')
  return import('./client')
}

afterEach(() => vi.unstubAllEnvs())

describe('API client', () => {
  it('refuses to call anything when a production build has no API address', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch')
    const { getJson, ApiNotConfiguredError, API_CONFIGURED } = await loadClient({ PROD: true })

    expect(API_CONFIGURED).toBe(false)
    await expect(getJson('/api/v1/overview')).rejects.toBeInstanceOf(ApiNotConfiguredError)
    expect(fetchSpy).not.toHaveBeenCalled()
    fetchSpy.mockRestore()
  })

  it('prefixes the configured API address, ignoring a trailing slash', async () => {
    server.use(http.get('https://api.example.test/api/v1/overview', () => HttpResponse.json({ ok: true })))
    const { getJson } = await loadClient({ PROD: true, VITE_API_URL: 'https://api.example.test/' })

    await expect(getJson('/api/v1/overview')).resolves.toEqual({ ok: true })
  })

  it("uses the API's problem detail as the error message", async () => {
    server.use(http.get('*/api/v1/tests', () =>
      HttpResponse.json({ title: 'Bad Request', status: 400, detail: 'window must be between 2 and 200' }, { status: 400 })))
    const { getJson } = await loadClient({ PROD: false })

    await expect(getJson('/api/v1/tests')).rejects.toMatchObject({ status: 400, message: 'window must be between 2 and 200' })
  })

  it('turns a network failure into a readable error', async () => {
    server.use(http.get('*/api/v1/tests', () => HttpResponse.error()))
    const { getJson } = await loadClient({ PROD: false })

    await expect(getJson('/api/v1/tests')).rejects.toMatchObject({ status: 0, message: expect.stringMatching(/Could not reach/) })
  })
})

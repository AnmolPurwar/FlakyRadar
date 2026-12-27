import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, delay, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { emptyOverview, overview } from '../test/fixtures'
import { renderAt } from '../test/render'
import { server } from '../test/server'

describe('Overview page', () => {
  it('shows the headline numbers, the class split and the top failure causes', async () => {
    server.use(http.get('*/api/v1/overview', () => HttpResponse.json(overview)))

    renderAt('/')

    expect(await screen.findByText('4.1%')).toBeInTheDocument() // overall flake rate, the hero number
    expect(screen.getByText('47m 12s')).toBeInTheDocument() // 2,832,000 ms lost to retries
    expect(screen.getByRole('img', { name: 'Broken: 1, Flaky: 3, Stable: 18, Not enough data: 2' })).toBeInTheDocument()

    const clusters = screen.getByRole('region', { name: 'Top failure causes' })
    expect(within(clusters).getByText('19 failed attempts')).toBeInTheDocument()
    expect(within(clusters).getByRole('link', { name: 'completeOrder' })).toHaveAttribute('href', '/tests/11')
  })

  it('explains an empty database instead of showing zeros', async () => {
    server.use(http.get('*/api/v1/overview', () => HttpResponse.json(emptyOverview)))

    renderAt('/')

    expect(await screen.findByText('No CI runs yet')).toBeInTheDocument()
    expect(screen.queryByText('Overall flake rate')).not.toBeInTheDocument()
  })

  it('shows an error with a working retry button', async () => {
    let calls = 0
    server.use(
      http.get('*/api/v1/overview', () => {
        calls += 1
        return calls === 1
          ? HttpResponse.json({ title: 'Internal Server Error', status: 500, detail: 'database unavailable' }, { status: 500 })
          : HttpResponse.json(overview)
      }),
    )

    renderAt('/')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Something went wrong')
    expect(alert).toHaveTextContent('database unavailable') // the API's problem detail, not a generic message

    await userEvent.click(within(alert).getByRole('button', { name: 'Try again' }))
    expect(await screen.findByText('4.1%')).toBeInTheDocument()
  })

  it('explains a slow first load (the free-tier API waking up)', async () => {
    server.use(http.get('*/api/v1/overview', async () => {
      await delay('infinite')
      return HttpResponse.json(overview)
    }))

    renderAt('/')

    expect(screen.getByRole('status')).toHaveTextContent('Loading…')
    expect(await screen.findByText('Waking up the API…', {}, { timeout: 5000 })).toBeInTheDocument()
  })
})

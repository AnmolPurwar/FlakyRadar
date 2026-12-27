import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { checkoutDetail } from '../test/fixtures'
import { renderAt } from '../test/render'
import { server } from '../test/server'

describe('Test detail page', () => {
  it('shows the metrics and one timeline column per run, oldest first', async () => {
    server.use(http.get('*/api/v1/tests/11', () => HttpResponse.json(checkoutDetail)))

    renderAt('/tests/11')

    expect(await screen.findByRole('heading', { name: 'completeOrder' })).toBeInTheDocument()
    const metrics = screen.getByRole('region', { name: 'Metrics' })
    expect(metrics).toHaveTextContent('13.3%')
    expect(metrics).toHaveTextContent('95% lower bound 5.3%')

    // every run column has a full text description, so the chart doesn't depend on colour
    const runs = screen.getAllByRole('img', { name: /^Run / })
    expect(runs).toHaveLength(3)
    expect(runs[0]).toHaveAccessibleName('Run 16 Dec, 09:30 UTC, push: Passed') // oldest on the left
    expect(runs[2]).toHaveAccessibleName('Run 18 Dec, 02:00 UTC, nightly: Failed (TIMEOUT) → Passed')
  })

  it('shows run details on hover and as a table', async () => {
    server.use(http.get('*/api/v1/tests/11', () => HttpResponse.json(checkoutDetail)))
    renderAt('/tests/11')
    const newest = (await screen.findAllByRole('img', { name: /^Run / }))[2]

    await userEvent.hover(newest)
    const tooltip = screen.getByRole('tooltip')
    expect(tooltip).toHaveTextContent('Attempt 1: Failed in 15s (TIMEOUT)')
    expect(tooltip).toHaveTextContent('Attempt 2: Passed in 4.1s')
    expect(tooltip).toHaveTextContent('2af9a59')

    await userEvent.click(screen.getByText('Show as table'))
    expect(screen.getAllByRole('row')).toHaveLength(4) // header + 3 runs
  })

  it('says not found for an unknown test, without a pointless retry button', async () => {
    server.use(
      http.get('*/api/v1/tests/999', () =>
        HttpResponse.json({ title: 'Not Found', status: 404, detail: 'No test with id 999' }, { status: 404 }),
      ),
    )

    renderAt('/tests/999')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Not found')
    expect(within(alert).queryByRole('button')).not.toBeInTheDocument()
  })

  it('explains a test that has no counted runs yet', async () => {
    server.use(http.get('*/api/v1/tests/11', () => HttpResponse.json({ ...checkoutDetail, history: [] })))

    renderAt('/tests/11')

    expect(await screen.findByText('No CI runs counted yet')).toBeInTheDocument()
  })
})

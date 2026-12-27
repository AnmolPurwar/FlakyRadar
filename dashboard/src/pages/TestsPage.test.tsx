import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { checkoutTest, loginTest, page } from '../test/fixtures'
import { renderAt } from '../test/render'
import { server } from '../test/server'

/** Records every /tests request so tests can assert the query parameters the page sends. */
function serveTests(respond: (url: URL) => ReturnType<typeof page>) {
  const requests: URL[] = []
  server.use(
    http.get('*/api/v1/tests', ({ request }) => {
      const url = new URL(request.url)
      requests.push(url)
      return HttpResponse.json(respond(url))
    }),
  )
  return requests
}

describe('Tests page', () => {
  it('lists tests with their class and metrics, linking to the detail page', async () => {
    serveTests(() => page([checkoutTest, loginTest]))

    renderAt('/tests')

    const row = (await screen.findByRole('link', { name: 'completeOrder' })).closest('tr')!
    expect(row).toHaveTextContent('Flaky')
    expect(row).toHaveTextContent('13.3%') // flake rate
    expect(row).toHaveTextContent('5.3%') // Wilson lower bound
    expect(row).toHaveTextContent('1m 1s') // retry time
    expect(screen.getByRole('link', { name: 'completeOrder' })).toHaveAttribute('href', '/tests/11')
    expect(screen.getByText('[standard_user]')).toBeInTheDocument() // data-provider parameters shown
  })

  it('sends the chosen filter and sort to the API', async () => {
    const requests = serveTests(() => page([checkoutTest]))
    renderAt('/tests')
    await screen.findByRole('link', { name: 'completeOrder' })

    await userEvent.click(screen.getByRole('button', { name: 'Flaky' }))
    await userEvent.selectOptions(screen.getByLabelText('Sort by'), 'retryCost')
    await userEvent.click(screen.getByLabelText('Show synthetic tests'))

    const last = requests.at(-1)!.searchParams
    expect(last.get('classification')).toBe('FLAKY')
    expect(last.get('sort')).toBe('retryCost')
    expect(last.get('includeSynthetic')).toBe('true')
    expect(screen.getByRole('button', { name: 'Flaky' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('pages through results', async () => {
    const requests = serveTests((url) => page([checkoutTest], 45, Number(url.searchParams.get('page'))))
    renderAt('/tests')

    expect(await screen.findByText('1–1 of 45')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Previous' })).toBeDisabled()

    await userEvent.click(screen.getByRole('button', { name: 'Next' }))

    expect(await screen.findByText('21–21 of 45')).toBeInTheDocument()
    expect(requests.at(-1)!.searchParams.get('page')).toBe('1')
  })

  it('says so when a class has no tests', async () => {
    serveTests(() => page([]))

    renderAt('/tests?classification=BROKEN')

    expect(await screen.findByText('No broken tests')).toBeInTheDocument()
  })

  it('shows API validation errors as an error state', async () => {
    server.use(
      http.get('*/api/v1/tests', () =>
        HttpResponse.json({ title: 'Bad Request', status: 400, detail: "Invalid request parameters." }, { status: 400 }),
      ),
    )

    renderAt('/tests')

    const alert = await screen.findByRole('alert')
    expect(within(alert).getByText(/Invalid request parameters/)).toBeInTheDocument()
  })
})

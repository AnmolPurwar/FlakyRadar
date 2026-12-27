import { setupServer } from 'msw/node'

/** Fake API for component tests. Each test installs the handlers it needs with server.use(...). */
export const server = setupServer()

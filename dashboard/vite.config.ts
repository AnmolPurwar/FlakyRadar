import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  // Relative asset paths: the built site works under any sub-path (GitHub Pages serves it at /FlakyRadar/)
  base: './',
  server: {
    port: 5173,
    // Local development: the browser calls /api/... on the Vite dev server, which forwards to the local API.
    // Same origin, so no CORS setup is needed locally.
    proxy: { '/api': 'http://localhost:8085' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    css: false,
  },
})

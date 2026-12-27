import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { HashRouter } from 'react-router'
import { App } from './App'
import { createQueryClient } from './api/hooks'
import './styles.css'

// Hash routes (#/tests/12): GitHub Pages serves static files only, so a path like /tests/12 would 404 on refresh.
createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <HashRouter>
      <App queryClient={createQueryClient()} />
    </HashRouter>
  </StrictMode>,
)

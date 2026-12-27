import { QueryClientProvider, type QueryClient } from '@tanstack/react-query'
import { Link, Route, Routes } from 'react-router'
import { Layout } from './components/Layout'
import { EmptyState } from './components/QueryState'
import { OverviewPage } from './pages/OverviewPage'
import { TestDetailPage } from './pages/TestDetailPage'
import { TestsPage } from './pages/TestsPage'

/** Routes and data provider. The router itself is chosen by the caller (hash router in the app, memory in tests). */
export function App({ queryClient }: { queryClient: QueryClient }) {
  return (
    <QueryClientProvider client={queryClient}>
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<OverviewPage />} />
          <Route path="tests" element={<TestsPage />} />
          <Route path="tests/:testId" element={<TestDetailPage />} />
          <Route
            path="*"
            element={
              <EmptyState title="Page not found">
                <Link to="/">Go to the overview</Link>
              </EmptyState>
            }
          />
        </Route>
      </Routes>
    </QueryClientProvider>
  )
}

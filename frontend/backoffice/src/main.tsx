import { MutationCache, QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { createBrowserRouter, RouterProvider } from 'react-router';
import { ApiError } from '@shared/api/client';
import './index.css';
import { routes } from './routes';

const queries: QueryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      retry: (count, error) => count < 1 && error instanceof ApiError && error.status >= 500,
    },
  },
  // Whether it worked or not, the page then shows what the server holds.
  mutationCache: new MutationCache({ onSettled: () => queries.invalidateQueries() }),
});

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queries}>
      <RouterProvider router={createBrowserRouter(routes, { basename: '/backoffice' })} />
    </QueryClientProvider>
  </StrictMode>,
);

import { useQuery } from '@tanstack/react-query';
import { api } from './api/client';
import type { Session } from './api/types';

/** Read in the browser only: rendered pages stay the same for everyone and can be cached. */
export function useSession() {
  return useQuery({ queryKey: ['session'], queryFn: () => api<Session>('/session'), staleTime: 60_000, retry: 1 });
}

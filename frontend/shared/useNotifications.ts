import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from './api/client';
import type { Audience } from './api/types';

const unread = ['notifications', 'unread'];

/** Asked again every minute while the page is open. A failure shows no number: it must never disturb the page. */
export function useUnread(audience: Audience, signedIn: boolean): number {
  const { data } = useQuery({
    queryKey: [...unread, audience], enabled: signedIn, retry: false, refetchInterval: 60_000,
    queryFn: () => api<{ unread: number }>(`/notifications/unread-count?audience=${audience}`),
  });
  return signedIn ? data?.unread ?? 0 : 0;
}

export function useMarkRead() {
  const queries = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => api<void>(`/notifications/${id}/read`, { method: 'POST' }),
    onSuccess: () => Promise.all([
      queries.invalidateQueries({ queryKey: ['/notifications'] }), queries.invalidateQueries({ queryKey: unread }),
    ]),
  });
}

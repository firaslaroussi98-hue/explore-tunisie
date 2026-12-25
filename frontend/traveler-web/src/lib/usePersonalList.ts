import { useQuery } from '@tanstack/react-query';
import { useSearchParams } from 'react-router';
import { pageNumber } from '@shared/components/Pager';
import { api } from '@shared/api/client';
import type { Page } from '@shared/api/types';

export function usePersonalList<T>(path: string) {
  const [search] = useSearchParams();
  const page = pageNumber(search.get('page'));
  return useQuery({ queryKey: [path, page], queryFn: () => api<Page<T>>(`${path}?page=${page}&size=10`), retry: 1 });
}

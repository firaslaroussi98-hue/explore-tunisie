import { useQuery } from '@tanstack/react-query';
import { useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { Page } from '@shared/api/types';
import { pageNumber } from '@shared/components/Pager';

/** One page of a list; the page number is in the address. */
export function useList<T>(path: string, filter: Record<string, string> = {}) {
  const [search] = useSearchParams();
  const query = new URLSearchParams({ ...filter, page: String(pageNumber(search.get('page'))), size: '20' }).toString();
  return useQuery({ queryKey: [path, query], queryFn: () => api<Page<T>>(`${path}?${query}`) });
}

import { apiFetch } from '@/lib/api/client';
import { apiConfig } from '@/lib/api/config';
import type { PageResponse } from '@/lib/api/types';
import type {
  ActivityDetail,
  ActivitySearchParams,
  ActivitySummary,
  Category,
  Destination,
} from '../types';

const base = apiConfig.catalogApiUrl;

function toQuery(params: ActivitySearchParams): string {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value));
    }
  });
  const query = search.toString();
  return query ? `?${query}` : '';
}

export const activitiesApi = {
  search(params: ActivitySearchParams): Promise<PageResponse<ActivitySummary>> {
    return apiFetch<PageResponse<ActivitySummary>>(`${base}/api/v1/activities${toQuery(params)}`);
  },

  getById(id: string): Promise<ActivityDetail> {
    return apiFetch<ActivityDetail>(`${base}/api/v1/activities/${id}`);
  },

  listCategories(): Promise<Category[]> {
    return apiFetch<Category[]>(`${base}/api/v1/categories`);
  },

  listDestinations(): Promise<Destination[]> {
    return apiFetch<Destination[]>(`${base}/api/v1/destinations`);
  },
};

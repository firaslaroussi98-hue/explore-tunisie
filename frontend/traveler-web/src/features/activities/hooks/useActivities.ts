import { useQuery } from '@tanstack/react-query';
import { activitiesApi } from '../api/activitiesApi';
import type { ActivitySearchParams } from '../types';

export function useActivities(params: ActivitySearchParams) {
  return useQuery({
    queryKey: ['activities', params],
    queryFn: () => activitiesApi.search(params),
    staleTime: 30_000,
  });
}

export function useActivity(id: string | undefined) {
  return useQuery({
    queryKey: ['activity', id],
    queryFn: () => activitiesApi.getById(id as string),
    enabled: Boolean(id),
  });
}

export function useCategories() {
  return useQuery({
    queryKey: ['categories'],
    queryFn: () => activitiesApi.listCategories(),
    staleTime: 5 * 60_000,
  });
}

export function useDestinations() {
  return useQuery({
    queryKey: ['destinations'],
    queryFn: () => activitiesApi.listDestinations(),
    staleTime: 5 * 60_000,
  });
}

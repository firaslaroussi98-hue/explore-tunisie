import { useQuery } from '@tanstack/react-query';
import { apiClient } from '@/lib/api/client';
import type { Schedule } from '../types';

export function useSchedules(activityId: string | undefined) {
  return useQuery({
    queryKey: ['schedules', activityId],
    queryFn: async () => {
      if (!activityId) throw new Error('Activity ID is required');
      const response = await apiClient.get<Schedule[]>(
        `/activities/${activityId}/schedules`
      );
      return response.data;
    },
    enabled: !!activityId,
  });
}

import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { apiClient } from '@/lib/api/client';
import type { PageResponse } from '@/lib/api/types';
import type { Review, CreateReviewRequest } from '../types';

export function useReviews({
  activityId,
  page = 0,
  size = 10,
}: {
  activityId?: string;
  page?: number;
  size?: number;
}) {
  return useQuery({
    queryKey: ['reviews', activityId, page, size],
    queryFn: async () => {
      const response = await apiClient.get<PageResponse<Review>>('/reviews', {
        params: { activityId, page, size },
      });
      return response.data;
    },
    enabled: !!activityId,
  });
}

export function useMyReviews(page = 0, size = 20) {
  return useQuery({
    queryKey: ['reviews', 'me', page, size],
    queryFn: async () => {
      const response = await apiClient.get<PageResponse<Review>>('/me/reviews', {
        params: { page, size },
      });
      return response.data;
    },
  });
}

export function useCreateReview() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (data: CreateReviewRequest) => {
      const response = await apiClient.post<Review>('/reviews', data);
      return response.data;
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ['reviews', variables.activityId] });
      queryClient.invalidateQueries({ queryKey: ['reviews', 'me'] });
    },
  });
}

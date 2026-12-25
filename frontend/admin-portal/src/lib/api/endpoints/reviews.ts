import { apiClient } from '../client';
import type {
  Review,
  PaginatedResponse,
  ReviewModerationDecision,
} from '@/types';

export const reviewsApi = {
  getPendingReviews: (page = 1, pageSize = 20) =>
    apiClient.get<PaginatedResponse<Review>>('/admin/reviews/pending', {
      page,
      pageSize,
    }),

  getReview: (id: string) => apiClient.get<Review>(`/admin/reviews/${id}`),

  moderateReview: (decision: ReviewModerationDecision) =>
    apiClient.post<void>('/admin/reviews/moderate', decision),

  getFlaggedReviews: (page = 1, pageSize = 20) =>
    apiClient.get<PaginatedResponse<Review>>('/admin/reviews/flagged', {
      page,
      pageSize,
    }),
};

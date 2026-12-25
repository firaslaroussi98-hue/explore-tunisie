import { api } from '@shared/api/client';
import type { ModeratedReview, Page } from '@shared/api/types';
import type { ReviewModerationDecision } from '@/types';

export const reviewsApi = {
  /** `page` starts at 1 on the screen and at 0 in the API. */
  getPendingReviews: (page: number, pageSize: number) =>
    api<Page<ModeratedReview>>(`/admin/reviews/pending?page=${page - 1}&size=${pageSize}`),

  moderateReview: ({ reviewId, approved, reason }: ReviewModerationDecision) =>
    api<ModeratedReview>(`/admin/reviews/${reviewId}/moderation`, {
      method: 'POST',
      body: JSON.stringify({ status: approved ? 'APPROVED' : 'REJECTED', moderatorNotes: reason }),
    }),
};

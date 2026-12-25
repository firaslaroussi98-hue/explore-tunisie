export interface Review {
  id: string;
  activityId: string;
  userId: string;
  userName: string;
  userAvatar?: string;
  rating: number; // 1-5
  comment: string;
  createdAt: string;
  updatedAt?: string;
  verifiedBooking: boolean;
}

export interface ActivityReviewsSummary {
  averageRating: number;
  totalReviews: number;
  ratingDistribution: {
    1: number;
    2: number;
    3: number;
    4: number;
    5: number;
  };
}

export interface CreateReviewRequest {
  activityId: string;
  bookingId?: string;
  rating: number;
  comment: string;
}

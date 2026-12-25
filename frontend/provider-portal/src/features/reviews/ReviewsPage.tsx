import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { reviewsApi } from '@/lib/api';
import { Card, CardHeader, CardTitle } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Star } from 'lucide-react';
import { formatRelativeTime } from '@/lib/utils';
import type { Review } from '@/types';

export const ReviewsPage: React.FC = () => {
  const { data: reviews, isLoading } = useQuery({
    queryKey: ['reviews'],
    queryFn: () => reviewsApi.list(),
  });

  const renderStars = (rating: number) => {
    return (
      <div className="flex items-center">
        {[1, 2, 3, 4, 5].map((star) => (
          <Star
            key={star}
            className={`w-4 h-4 ${
              star <= rating
                ? 'text-yellow-400 fill-yellow-400'
                : 'text-gray-300'
            }`}
          />
        ))}
      </div>
    );
  };

  if (isLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600" />
      </div>
    );
  }

  const averageRating =
    reviews && reviews.length > 0
      ? (
          reviews.reduce((sum, review) => sum + review.rating, 0) /
          reviews.length
        ).toFixed(1)
      : '0.0';

  return (
    <div className="space-y-6">
      <h1 className="text-3xl font-bold text-gray-900">Reviews</h1>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <Card>
          <div className="text-center">
            <p className="text-sm text-gray-600">Average Rating</p>
            <p className="text-4xl font-bold text-gray-900 mt-2">
              {averageRating}
            </p>
            <div className="flex justify-center mt-2">
              {renderStars(parseFloat(averageRating))}
            </div>
            <p className="text-sm text-gray-600 mt-2">
              {reviews?.length || 0} reviews
            </p>
          </div>
        </Card>

        <Card className="md:col-span-2">
          <div className="grid grid-cols-5 gap-2">
            {[5, 4, 3, 2, 1].map((rating) => {
              const count =
                reviews?.filter((r) => r.rating === rating).length || 0;
              const percentage =
                reviews && reviews.length > 0
                  ? (count / reviews.length) * 100
                  : 0;

              return (
                <React.Fragment key={rating}>
                  <div className="flex items-center">
                    <span className="text-sm font-medium">{rating}</span>
                    <Star className="w-3 h-3 ml-1 text-yellow-400 fill-yellow-400" />
                  </div>
                  <div className="col-span-3 flex items-center">
                    <div className="w-full bg-gray-200 rounded-full h-2">
                      <div
                        className="bg-yellow-400 h-2 rounded-full"
                        style={{ width: `${percentage}%` }}
                      />
                    </div>
                  </div>
                  <div className="text-sm text-gray-600 text-right">{count}</div>
                </React.Fragment>
              );
            })}
          </div>
        </Card>
      </div>

      <Card padding={false}>
        <div className="p-6 border-b border-gray-200">
          <CardTitle>All Reviews</CardTitle>
        </div>
        <div className="divide-y divide-gray-200">
          {reviews && reviews.length > 0 ? (
            reviews.map((review) => (
              <div key={review.id} className="p-6">
                <div className="flex items-start justify-between">
                  <div className="flex-1">
                    <div className="flex items-center space-x-3">
                      <p className="font-medium text-gray-900">
                        {review.userName}
                      </p>
                      {renderStars(review.rating)}
                      <span className="text-sm text-gray-500">
                        {formatRelativeTime(review.createdAt)}
                      </span>
                    </div>
                    <p className="mt-2 text-gray-700">{review.comment}</p>
                    {review.response && (
                      <div className="mt-4 pl-4 border-l-2 border-blue-500">
                        <p className="text-sm font-medium text-gray-900">
                          Your Response
                        </p>
                        <p className="mt-1 text-sm text-gray-700">
                          {review.response}
                        </p>
                        <p className="mt-1 text-xs text-gray-500">
                          {review.respondedAt &&
                            formatRelativeTime(review.respondedAt)}
                        </p>
                      </div>
                    )}
                  </div>
                </div>
              </div>
            ))
          ) : (
            <div className="p-12 text-center text-gray-500">
              No reviews yet
            </div>
          )}
        </div>
      </Card>
    </div>
  );
};

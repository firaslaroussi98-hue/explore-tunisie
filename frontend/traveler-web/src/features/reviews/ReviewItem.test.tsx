import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { Review } from './types';

// Simple review item component for testing
const ReviewItem = ({ review }: { review: Review }) => (
  <article className="border-b py-4" aria-label={`Review by ${review.userName}`}>
    <div className="flex items-center gap-2">
      <span className="font-semibold">{review.userName}</span>
      {review.verifiedBooking && (
        <span className="text-xs bg-green-100 text-green-800 px-2 py-0.5 rounded-full" aria-label="Verified booking">
          Verified
        </span>
      )}
    </div>
    <div className="flex items-center my-1" role="img" aria-label={`${review.rating} out of 5 stars`}>
      {Array.from({ length: 5 }, (_, i) => (
        <span key={i} className={i < review.rating ? 'text-yellow-400' : 'text-gray-300'}>
          ★
        </span>
      ))}
    </div>
    <p className="text-gray-700">{review.comment}</p>
    <time className="text-sm text-gray-500" dateTime={review.createdAt}>
      {new Date(review.createdAt).toLocaleDateString()}
    </time>
  </article>
);

const mockReview: Review = {
  id: 'rev-1',
  activityId: 'act-1',
  userId: 'user-1',
  userName: 'Amira Ben Ali',
  rating: 5,
  comment: 'Incredible experience in El Haouaria! The caves were stunning.',
  createdAt: '2026-11-01T10:00:00Z',
  verifiedBooking: true,
};

describe('ReviewItem Component', () => {
  it('renders review details correctly', () => {
    render(<ReviewItem review={mockReview} />);

    expect(screen.getByText('Amira Ben Ali')).toBeInTheDocument();
    expect(screen.getByText('Incredible experience in El Haouaria! The caves were stunning.')).toBeInTheDocument();
    expect(screen.getByText('Verified')).toBeInTheDocument();
  });

  it('provides accessible rating information', () => {
    render(<ReviewItem review={mockReview} />);

    expect(screen.getByRole('img', { name: '5 out of 5 stars' })).toBeInTheDocument();
  });

  it('marks article with accessible label', () => {
    render(<ReviewItem review={mockReview} />);

    expect(screen.getByRole('article', { name: 'Review by Amira Ben Ali' })).toBeInTheDocument();
  });
});

import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { BookingSummary } from './types';

const BookingCard = ({ booking }: { booking: BookingSummary }) => {
  const statusColors: Record<BookingSummary['status'], string> = {
    CONFIRMED: 'bg-green-100 text-green-800',
    PENDING_PAYMENT: 'bg-yellow-100 text-yellow-800',
    COMPLETED: 'bg-blue-100 text-blue-800',
    CANCELLED: 'bg-red-100 text-red-800',
    EXPIRED: 'bg-gray-100 text-gray-800',
  };

  return (
    <div className="border rounded-lg p-4 shadow-sm" data-testid="booking-card">
      <div className="flex justify-between items-start">
        <h3 className="text-lg font-bold">{booking.activityTitle}</h3>
        <span className={`px-2 py-1 text-xs rounded-full font-semibold ${statusColors[booking.status]}`}>
          {booking.status}
        </span>
      </div>
      <div className="mt-2 text-sm text-gray-600">
        <p>Participants: {booking.participantsCount}</p>
        <p>Total: {booking.totalAmount} {booking.currency}</p>
        <time dateTime={booking.startTime}>
          {new Date(booking.startTime).toLocaleDateString()}
        </time>
      </div>
    </div>
  );
};

describe('BookingCard Integration', () => {
  const mockBooking: BookingSummary = {
    id: 'b-123',
    scheduleId: 's-456',
    userId: 'u-789',
    status: 'CONFIRMED',
    participantsCount: 2,
    totalAmount: 90,
    currency: 'TND',
    activityTitle: 'El Haouaria Falconry Tour',
    activitySlug: 'el-haouaria-falconry',
    startTime: '2026-11-15T09:00:00Z',
    createdAt: '2026-11-07T12:00:00Z',
  };

  it('renders booking summary correctly with confirmed status', () => {
    render(<BookingCard booking={mockBooking} />);

    expect(screen.getByText('El Haouaria Falconry Tour')).toBeInTheDocument();
    expect(screen.getByText('CONFIRMED')).toBeInTheDocument();
    expect(screen.getByText(/Participants: 2/)).toBeInTheDocument();
    expect(screen.getByText(/Total: 90 TND/)).toBeInTheDocument();
  });

  it('renders pending payment status styling', () => {
    const pendingBooking: BookingSummary = {
      ...mockBooking,
      status: 'PENDING_PAYMENT',
    };

    render(<BookingCard booking={pendingBooking} />);
    const badge = screen.getByText('PENDING_PAYMENT');
    expect(badge).toHaveClass('bg-yellow-100');
  });

  it('renders cancelled status styling', () => {
    const cancelledBooking: BookingSummary = {
      ...mockBooking,
      status: 'CANCELLED',
    };

    render(<BookingCard booking={cancelledBooking} />);
    const badge = screen.getByText('CANCELLED');
    expect(badge).toHaveClass('bg-red-100');
  });
});

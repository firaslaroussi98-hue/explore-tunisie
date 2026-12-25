import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router-dom';
import { useBookings } from '../hooks/useBookings';
import { Card } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { EmptyState } from '@/components/ui/EmptyState';
import { Pagination } from '@/components/ui/Pagination';
import { CardSkeleton } from '@/components/ui/LoadingSkeleton';
import { PriceDisplay } from '@/components/ui/PriceDisplay';
import type { BookingStatus } from '../types';

export function MyBookingsPage() {
  const { t } = useTranslation();
  const [page, setPage] = useState(0);
  const { data: bookings, isLoading } = useBookings(page, 10);

  const getStatusBadge = (status: BookingStatus) => {
    const variants: Record<BookingStatus, 'success' | 'warning' | 'danger' | 'info' | 'default'> = {
      CONFIRMED: 'success',
      PENDING_PAYMENT: 'warning',
      COMPLETED: 'info',
      CANCELLED: 'danger',
      EXPIRED: 'default',
    };

    return (
      <Badge variant={variants[status]} size="sm">
        {t(`booking.status.${status.toLowerCase()}`)}
      </Badge>
    );
  };

  if (isLoading) {
    return (
      <div className="container mx-auto max-w-4xl px-4 py-8">
        <h1 className="text-3xl font-bold text-slate-900 mb-6">{t('bookings.myBookings')}</h1>
        <div className="space-y-4">
          {Array.from({ length: 3 }).map((_, i) => (
            <CardSkeleton key={i} />
          ))}
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 py-8">
      <div className="container mx-auto max-w-4xl px-4">
        <h1 className="text-3xl font-bold text-slate-900 mb-6">
          {t('bookings.myBookings', 'My Bookings')}
        </h1>

        {bookings && bookings.totalElements > 0 ? (
          <>
            <div className="space-y-4">
              {bookings.items.map((booking: any) => (
                <Card key={booking.id} hover>
                  <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
                    <div className="flex-1">
                      <div className="flex items-center gap-3 mb-2">
                        <h3 className="text-lg font-semibold text-slate-900">
                          {booking.activityTitle}
                        </h3>
                        {getStatusBadge(booking.status)}
                      </div>
                      <div className="space-y-1 text-sm text-slate-600">
                        <p className="flex items-center gap-2">
                          <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
                          </svg>
                          {new Date(booking.startTime).toLocaleDateString(undefined, {
                            weekday: 'short',
                            year: 'numeric',
                            month: 'short',
                            day: 'numeric',
                          })}
                        </p>
                        <p className="flex items-center gap-2">
                          <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z" />
                          </svg>
                          {booking.participantsCount} {t('bookings.participants')}
                        </p>
                      </div>
                    </div>

                    <div className="flex flex-col md:items-end gap-3">
                      <PriceDisplay
                        amount={booking.totalAmount}
                        currency={booking.currency}
                        size="md"
                      />
                      <Link to={`/bookings/${booking.id}`}>
                        <Button variant="outline" size="sm">
                          {t('bookings.viewDetails', 'View Details')}
                        </Button>
                      </Link>
                    </div>
                  </div>

                  {booking.status === 'PENDING_PAYMENT' && booking.holdExpiresAt && (
                    <div className="mt-4 pt-4 border-t border-slate-200">
                      <p className="text-sm text-amber-600">
                        {t('bookings.completePayment', 'Complete payment by')}{' '}
                        {new Date(booking.holdExpiresAt).toLocaleString()}
                      </p>
                    </div>
                  )}
                </Card>
              ))}
            </div>

            <Pagination
              currentPage={page}
              totalPages={bookings.totalPages}
              onPageChange={setPage}
            />
          </>
        ) : (
          <EmptyState
            title={t('bookings.noBookings', 'No bookings yet')}
            description={t(
              'bookings.noBookingsDescription',
              'Start exploring activities and make your first booking'
            )}
            action={{
              label: t('bookings.browseActivities', 'Browse Activities'),
              onClick: () => (window.location.href = '/activities'),
            }}
          />
        )}
      </div>
    </div>
  );
}

import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { BookingMonth, EarningsMonth, ReviewMonth } from '@shared/api/types';
import { Loading, Notice } from '@shared/components/Notice';
import { formatMoney, formatMonth, formatRating } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { useProblem } from '@shared/useProblem';
import { addMonths, monthOr } from '../lib/month';

const shown = 6;

/** Six months, by the month of the outing. When one service does not answer, the figures of the others are still there. */
export function MonthFigures({ today }: { today: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const problem = useProblem();
  const [search] = useSearchParams();
  const last = monthOr(search.get('until'), addMonths(today.slice(0, 7), 1));
  const first = addMonths(last, 1 - shown);
  const range = `from=${first}&to=${last}`;
  const bookings = useQuery({ queryKey: ['/provider/bookings/months', range], queryFn: () => api<{ months: BookingMonth[] }>(`/provider/bookings/months?${range}`) });
  const earnings = useQuery({ queryKey: ['/provider/earnings/months', range], queryFn: () => api<{ currency: string; months: EarningsMonth[] }>(`/provider/earnings/months?${range}`) });
  const reviews = useQuery({ queryKey: ['/provider/reviews/months', range], queryFn: () => api<{ months: ReviewMonth[] }>(`/provider/reviews/months?${range}`) });
  const all = [bookings, earnings, reviews];
  const most = Math.max(1, ...(bookings.data?.months ?? []).map(({ places, participants }) => Math.max(places, participants)));
  const part = (number: number) => `${(100 * number) / most}%`;
  const facts = (booked: Omit<BookingMonth, 'month'> | undefined, earned: number | undefined, rating?: ReviewMonth) => [
    booked && t('overview.bookings', { number: booked.bookings }),
    booked && t('overview.cancelled', { number: booked.cancellations }),
    earned !== undefined && earnings.data && t('overview.earned', { amount: formatMoney(earned, earnings.data.currency, language) }),
    rating && t('overview.monthRating', { rating: formatRating(rating.averageRating, language), total: rating.reviews }),
  ].filter(Boolean).join(' · ');
  const none = { bookings: 0, participants: 0, places: 0, cancellations: 0 };

  return (
    <>
      <p className="mb-6 max-w-prose text-muted">{t('overview.monthsHint')}</p>
      <nav className="mb-6 flex flex-wrap items-center gap-3" aria-label={t('overview.period')}>
        <Link className="button-quiet" preventScrollReset to={`?until=${addMonths(last, -shown)}`}>{t('common.previous')}</Link>
        <h3 className="order-first w-full sm:order-none sm:w-auto" aria-live="polite">{formatMonth(first, language)} – {formatMonth(last, language)}</h3>
        <Link className="button-quiet" preventScrollReset to={`?until=${addMonths(last, shown)}`}>{t('common.next')}</Link>
      </nav>
      {all.some((query) => query.isPending) ? <Loading /> : (
        <>
          {all.some((query) => query.data) && (
            <ol className="divide-y divide-line border-y border-line">
              {Array.from({ length: shown }, (_, index) => addMonths(first, index)).map((month) => {
                const booked = bookings.data && (bookings.data.months.find((one) => one.month === month) ?? none);
                const rating = reviews.data?.months.find((one) => one.month === month);
                const earned = earnings.data && (earnings.data.months.find((one) => one.month === month)?.earned ?? 0);
                return (
                  <li key={month} className="space-y-1 py-3">
                    <h4 className="font-medium first-letter:uppercase">{formatMonth(month, language)}</h4>
                    {booked && (booked.places > 0 || booked.participants > 0
                      ? (
                        <>
                          <p>{t('sessions.taken', { reserved: booked.participants, capacity: booked.places })}</p>
                          {/* The words above say the same; every month has the same scale. */}
                          <div aria-hidden="true" className="relative h-3">
                            <div className="absolute inset-y-0 start-0 rounded-e bg-line" style={{ width: part(booked.places) }} />
                            <div className="absolute inset-y-0 start-0 rounded-e bg-sea" style={{ width: part(booked.participants) }} />
                          </div>
                        </>
                      )
                      : <p className="text-muted">{t('overview.noDatesMonth')}</p>)}
                    {/* A row of zeros says nothing more than "no dates". */}
                    {(!booked || booked.places > 0 || booked.bookings > 0 || booked.cancellations > 0 || !!earned || rating) && <p className="text-sm">{facts(booked, earned, rating)}</p>}
                  </li>
                );
              })}
              {(bookings.data || earnings.data) && (
                <li className="space-y-1 py-3">
                  <h4 className="font-medium">{t('overview.total')}</h4>
                  <p className="text-sm">{facts(
                    bookings.data?.months.reduce((sum, one) => ({ ...none, bookings: sum.bookings + one.bookings, cancellations: sum.cancellations + one.cancellations }), none),
                    earnings.data?.months.reduce((sum, one) => sum + one.earned, 0),
                  )}</p>
                </li>
              )}
            </ol>
          )}
          {all.filter((query) => query.isError).map((query, index) => <Notice key={index} onRetry={() => void query.refetch()}>{problem(query.error)}</Notice>)}
        </>
      )}
    </>
  );
}

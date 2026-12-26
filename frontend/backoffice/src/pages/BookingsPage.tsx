import { useTranslation } from 'react-i18next';
import type { BookingSummary } from '@shared/api/types';
import { formatDateTime, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { Status } from '../components/Status';
import { useList } from '../lib/useList';

export function BookingsPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useList<BookingSummary>('/provider/bookings');
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.bookings')}</h1>
      <List query={query} empty={t('bookings.empty')}>
        {(booking) => (
          <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-1">
            <div>
              <h2 className="text-lg" dir="auto">{booking.activityTitle}</h2>
              <p className="text-muted">
                {t('bookings.participants', { participants: booking.participantsCount })} · {formatMoney(booking.totalAmount, booking.totalCurrency, language)}
              </p>
              {booking.createdAt && <p className="text-sm text-muted">{t('bookings.bookedOn', { date: formatDateTime(booking.createdAt, language) })}</p>}
            </div>
            <Status of="booking" value={booking.status} />
          </div>
        )}
      </List>
    </>
  );
}

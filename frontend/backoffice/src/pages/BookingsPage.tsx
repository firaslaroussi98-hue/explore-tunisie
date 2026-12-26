import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { ProviderBooking } from '@shared/api/types';
import { formatDateTime, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { Status } from '../components/Status';
import { useList } from '../lib/useList';

export function BookingsPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useList<ProviderBooking>('/provider/bookings');
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.bookings')}</h1>
      <List query={query} empty={t('bookings.empty')}>
        {(booking) => (
          <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-1">
            <div>
              <h2 className="text-lg"><Link className="inline-block py-1 text-sea underline underline-offset-4" to={`/${language}/sessions/${booking.scheduleId}`}><bdi>{booking.activityTitle}</bdi></Link></h2>
              <p className="first-letter:uppercase">{formatDateTime(booking.sessionStartAt, language)}</p>
              {booking.contactName && <p><bdi>{booking.contactName}</bdi></p>}
              <p className="text-muted">
                {t('bookings.participants', { participants: booking.participantsCount })} · {formatMoney(booking.totalAmount, booking.totalCurrency, language)}
              </p>
              <p className="text-sm text-muted">{t('bookings.bookedOn', { date: formatDateTime(booking.createdAt, language) })}</p>
            </div>
            <Status of="booking" value={booking.status} />
          </div>
        )}
      </List>
    </>
  );
}

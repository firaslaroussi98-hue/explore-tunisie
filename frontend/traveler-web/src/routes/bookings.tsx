import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { Loading, Notice } from '@shared/components/Notice';
import { Pager } from '@shared/components/Pager';
import { PersonalPage } from '@/components/PersonalPage';
import type { MyBooking } from '@shared/api/types';
import { formatDateTime, formatMoney, formatTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { usePersonalList } from '@/lib/usePersonalList';
import { createI18n } from '@/i18n';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { pageMeta } from '@/lib/pageMeta';
import type { Route } from './+types/bookings';

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return [
    ...pageMeta({ title: createI18n(language, '').t('bookings.title'), pathname: location.pathname, site: matches[0].loaderData }),
    { name: 'robots', content: 'noindex' },
  ];
}

export default function Bookings() {
  const { t } = useTranslation();
  return <PersonalPage title={t('bookings.title')}><BookingList /></PersonalPage>;
}

function BookingList() {
  const { t } = useTranslation();
  const language = useLanguage();
  const { data, isPending, refetch } = usePersonalList<MyBooking>('/me/bookings');
  if (isPending) return <Loading />;
  if (!data) return <Notice onRetry={() => void refetch()}>{t('error.unavailable')}</Notice>;
  if (data.items.length === 0) return <Notice>{t('bookings.empty')}</Notice>;
  return (
    <>
      <ul className="divide-y divide-line border-y border-line">
        {data.items.map((booking) => (
          <li key={booking.id} className="flex flex-wrap justify-between gap-4 py-5">
            <div>
              <h2 className="text-xl"><Link className="inline-block py-1 text-sea underline underline-offset-4" to={`/${language}/bookings/${booking.id}`}><bdi>{booking.activityTitle}</bdi></Link></h2>
              <p className="first-letter:uppercase">{formatDateTime(booking.sessionStartAt, language)}</p>
              <p className="text-muted">{t('bookings.participants', { participants: booking.participantsCount })}</p>
              {booking.status === 'PENDING_PAYMENT' && booking.holdExpiresAt && (
                <p>{t('bookings.payBefore', { time: formatTime(booking.holdExpiresAt, language) })}</p>
              )}
            </div>
            <div className="text-end">
              <p className="font-medium">{formatMoney(booking.totalAmount, booking.totalCurrency, language)}</p>
              <p className="text-muted">{t(`bookings.status.${booking.status}`)}</p>
            </div>
          </li>
        ))}
      </ul>
      <Pager page={data.page} totalPages={data.totalPages} />
    </>
  );
}

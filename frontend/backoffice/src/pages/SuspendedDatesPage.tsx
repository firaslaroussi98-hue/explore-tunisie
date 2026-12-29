import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { SuspendedDate } from '@shared/api/types';
import { formatDateTime, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { useList } from '../lib/useList';

/** People paid for these dates, but the activity or its provider is suspended, or the licence for nights is gone. Nothing is cancelled by itself: support decides. */
export function SuspendedDatesPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useList<SuspendedDate>('/admin/schedules/suspended');
  return (
    <div className="max-w-3xl">
      <h1 className="mb-4 text-4xl">{t('nav.support/suspended')}</h1>
      <p className="mb-6 max-w-prose">{t('suspended.hint')}</p>
      <List query={query} empty={t('suspended.empty')} keyOf={(date) => date.scheduleId}>
        {(date) => (
          <article className="space-y-1">
            <h2 className="flex flex-wrap items-center gap-3 text-lg">
              <bdi>{date.activityTitle}</bdi>
              <span className="rounded bg-red-100 px-2 text-sm font-normal text-red-900">{t(`suspended.${date.suspended}`)}</span>
            </h2>
            <p className="first-letter:uppercase">{formatDateTime(date.startAt, language)}</p>
            <p className="text-muted">
              {t('support.dateHint', { number: date.paidBookings })} · {t('bookings.participants', { participants: date.participants })} · {t('suspended.paid', { amount: formatMoney(date.totalAmount, date.currency, language) })}
            </p>
            <Link className="inline-flex min-h-11 items-center text-sea underline underline-offset-4" to={`/${language}/support/bookings?number=${date.bookingId}`}>{t('suspended.open')}</Link>
          </article>
        )}
      </List>
    </div>
  );
}

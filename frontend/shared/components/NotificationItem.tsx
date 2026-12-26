import type { UseMutationResult } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { AppNotification } from '../api/types';
import { formatDateTime, formatMoney } from '../format';
import { useLanguage } from '../useLanguage';

interface Props {
  notification: AppNotification;
  /** The page about it. */
  to: string;
  markRead: UseMutationResult<void, Error, string>;
}

/** The service says what happened; the words are here, in the language of the page. */
export function NotificationItem({ notification: { id, type, details, isRead, createdAt }, to, markRead }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const by = type === 'BOOKING_CANCELLED' ? `.${details.cancelledBy ?? 'UNKNOWN'}` : '';
  return (
    <div className="flex flex-wrap items-center justify-between gap-4">
      <div className="min-w-0">
        <h2 className={`flex flex-wrap items-center gap-x-3 text-lg ${isRead ? '' : 'font-semibold'}`}>
          <Link to={to} className="inline-block py-1 text-sea underline underline-offset-4" onClick={() => { if (!isRead) markRead.mutate(id); }}>
            {t(`notifications.types.${type}${by}`)}
          </Link>
          {!isRead && <span className="border border-line px-2 py-0.5 text-sm font-medium">{t('notifications.new')}</span>}
        </h2>
        {details.activityTitle && <p><bdi>{details.activityTitle}</bdi></p>}
        {details.startAt && <p className="first-letter:uppercase">{formatDateTime(details.startAt, language)}</p>}
        {details.participants !== undefined && <p>{t('notifications.people', { people: details.participants })}</p>}
        {!!details.amount && details.currency && (
          <p>{t(type === 'BOOKING_CANCELLED' ? 'notifications.refund' : 'notifications.amount', { amount: formatMoney(details.amount, details.currency, language) })}</p>
        )}
        <p className="text-sm text-muted">{t('notifications.received', { date: formatDateTime(createdAt, language) })}</p>
      </div>
      {!isRead && (
        <button type="button" className="button-quiet" disabled={markRead.isPending} onClick={() => markRead.mutate(id)}>
          {t('notifications.markRead')}
        </button>
      )}
    </div>
  );
}

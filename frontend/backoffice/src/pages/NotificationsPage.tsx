import { useTranslation } from 'react-i18next';
import type { AppNotification } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { NotificationItem } from '@shared/components/NotificationItem';
import { useLanguage } from '@shared/useLanguage';
import { useMarkRead } from '@shared/useNotifications';
import { List } from '../components/List';
import { useList } from '../lib/useList';

function pageOf({ type, details }: AppNotification): string {
  if (type.startsWith('ACTIVITY_')) return `activities/${details.activityId}`;
  if (type.startsWith('PROVIDER_BOOKING_')) return `sessions/${details.scheduleId}`;
  if (type === 'PROVIDER_REVIEW_PUBLISHED') return 'reviews';
  if (type.startsWith('PARTNER_')) return 'partner';
  if (type.startsWith('PROVIDER_NAME_')) return 'profile';
  if (type === 'PROVIDER_BANK_DETAILS_CHANGED') return 'earnings';
  return 'application';
}

export function NotificationsPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useList<AppNotification>('/notifications', { audience: 'PROVIDER' });
  const markRead = useMarkRead();
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.notifications')}</h1>
      <Failure error={markRead.error} />
      <List query={query} empty={t('notifications.empty')}>
        {(notification) => <NotificationItem notification={notification} to={`/${language}/${pageOf(notification)}`} markRead={markRead} />}
      </List>
    </>
  );
}

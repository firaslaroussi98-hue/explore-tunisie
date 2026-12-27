import { useTranslation } from 'react-i18next';
import { Loading, Notice } from '@shared/components/Notice';
import { Pager } from '@shared/components/Pager';
import { PersonalPage } from '@/components/PersonalPage';
import type { AppNotification } from '@shared/api/types';
import { NotificationItem } from '@shared/components/NotificationItem';
import { useLanguage } from '@shared/useLanguage';
import { useMarkRead } from '@shared/useNotifications';
import { usePersonalList } from '@/lib/usePersonalList';
import { createI18n } from '@/i18n';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { pageMeta } from '@/lib/pageMeta';
import type { Route } from './+types/notifications';

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return [
    ...pageMeta({ title: createI18n(language, '').t('notifications.title'), pathname: location.pathname, site: matches[0].loaderData }),
    { name: 'robots', content: 'noindex' },
  ];
}

export default function Notifications() {
  const { t } = useTranslation();
  return <PersonalPage title={t('notifications.title')}><NotificationList /></PersonalPage>;
}

function NotificationList() {
  const { t } = useTranslation();
  const language = useLanguage();
  const { data, isPending, refetch } = usePersonalList<AppNotification>('/notifications');
  const markRead = useMarkRead();
  if (isPending) return <Loading />;
  if (!data) return <Notice onRetry={() => void refetch()}>{t('error.unavailable')}</Notice>;
  if (data.items.length === 0) return <Notice>{t('notifications.empty')}</Notice>;
  return (
    <>
      {markRead.isError && <p role="alert" className="mb-4">{t('error.unavailable')}</p>}
      <ul className="divide-y divide-line border-y border-line">
        {data.items.map((notification) => (
          <li key={notification.id} className="py-5">
            <NotificationItem notification={notification} markRead={markRead}
                              to={`/${language}/bookings${notification.details.bookingId ? `/${notification.details.bookingId}${notification.type === 'REVIEW_REMINDER' ? '/review' : ''}` : ''}`} />
          </li>
        ))}
      </ul>
      <Pager page={data.page} totalPages={data.totalPages} />
    </>
  );
}

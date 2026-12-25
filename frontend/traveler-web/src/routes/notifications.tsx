import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Loading, Notice } from '@shared/components/Notice';
import { Pager } from '@shared/components/Pager';
import { PersonalPage } from '@/components/PersonalPage';
import { api } from '@shared/api/client';
import type { NotificationSummary } from '@shared/api/types';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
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
  const queries = useQueryClient();
  const { data, isPending, refetch } = usePersonalList<NotificationSummary>('/notifications');
  const markRead = useMutation({
    mutationFn: (id: string) => api<void>(`/notifications/${id}/read`, { method: 'POST' }),
    onSuccess: () => queries.invalidateQueries({ queryKey: ['/notifications'] }),
  });
  if (isPending) return <Loading />;
  if (!data) return <Notice onRetry={() => void refetch()}>{t('error.unavailable')}</Notice>;
  if (data.items.length === 0) return <Notice>{t('notifications.empty')}</Notice>;
  return (
    <>
      {markRead.isError && <p role="alert" className="mb-4">{t('error.unavailable')}</p>}
      <ul className="divide-y divide-line border-y border-line">
        {data.items.map((notification) => (
          <li key={notification.id} className="flex flex-wrap items-center justify-between gap-4 py-5">
            <div>
              {/* The service writes messages in English until milestone 8. */}
              <h2 lang="en" dir="ltr" className={notification.isRead ? 'text-lg' : 'text-lg font-semibold'}>{notification.subject}</h2>
              <p className="text-sm text-muted">
                {formatDateTime(notification.createdAt, language)}{language !== 'en' && ` · ${t('notifications.original')}`}
              </p>
            </div>
            {!notification.isRead && (
              <button type="button" className="button-quiet" disabled={markRead.isPending} onClick={() => markRead.mutate(notification.id)}>
                {t('notifications.markRead')}
              </button>
            )}
          </li>
        ))}
      </ul>
      <Pager page={data.page} totalPages={data.totalPages} />
    </>
  );
}

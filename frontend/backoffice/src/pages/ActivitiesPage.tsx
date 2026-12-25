import { useTranslation } from 'react-i18next';
import type { ProviderActivity } from '@shared/api/types';
import { formatDuration, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { Status } from '../components/Status';
import { useList } from '../lib/useList';

export function ActivitiesPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useList<ProviderActivity>('/provider/activities');
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.activities')}</h1>
      <p className="mb-6 text-muted">{t('activities.editorLater')}</p>
      <List query={query} empty={t('activities.empty')}>
        {(activity) => (
          <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-1">
            <div>
              <h2 className="text-lg" dir="auto">{activity.title ?? activity.slug}</h2>
              <p className="text-muted">
                {[
                  activity.durationMinutes ? formatDuration(activity.durationMinutes, language) : '',
                  activity.priceAmount != null && activity.priceCurrency ? formatMoney(activity.priceAmount, activity.priceCurrency, language) : '',
                ].filter(Boolean).join(' · ')}
              </p>
            </div>
            <Status of="activity" value={activity.status} />
          </div>
        )}
      </List>
    </>
  );
}

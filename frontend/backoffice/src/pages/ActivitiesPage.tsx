import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { ActivityLine } from '@shared/api/types';
import { ActivityLines } from '../components/ActivityLines';
import { useList } from '../lib/useList';

export function ActivitiesPage() {
  const { t } = useTranslation();
  const query = useList<ActivityLine>('/provider/activities');
  return (
    <>
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <h1 className="text-4xl">{t('nav.activities')}</h1>
        <Link className="button" to="new">{t('activity.new')}</Link>
      </div>
      <ActivityLines query={query} empty={t('activities.empty')} />
    </>
  );
}

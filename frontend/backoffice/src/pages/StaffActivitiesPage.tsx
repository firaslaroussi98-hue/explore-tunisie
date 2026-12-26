import { useTranslation } from 'react-i18next';
import { useSearchParams } from 'react-router';
import type { ActivityLine } from '@shared/api/types';
import { ActivityLines } from '../components/ActivityLines';
import { StatusFilter } from '../components/StatusFilter';
import { useList } from '../lib/useList';

const statuses = ['PENDING_REVIEW', 'PUBLISHED', 'SUSPENDED'];

export function StaffActivitiesPage() {
  const { t } = useTranslation();
  const [search] = useSearchParams();
  const wanted = search.get('status') ?? '';
  const status = statuses.includes(wanted) ? wanted : 'PENDING_REVIEW';
  const query = useList<ActivityLine>('/admin/activities', { status });
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.staff/activities')}</h1>
      <StatusFilter of="activity" statuses={statuses} current={status} />
      <ActivityLines query={query} empty={t('staff.noActivities')} staff />
    </>
  );
}

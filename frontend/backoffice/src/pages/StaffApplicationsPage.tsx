import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import type { ProviderApplication } from '@shared/api/types';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { Status } from '../components/Status';
import { StatusFilter } from '../components/StatusFilter';
import { useList } from '../lib/useList';

const statuses = ['SUBMITTED', 'CHANGES_REQUESTED', 'APPROVED', 'REJECTED'];

export function StaffApplicationsPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const [search] = useSearchParams();
  const wanted = search.get('status') ?? '';
  const status = statuses.includes(wanted) ? wanted : 'SUBMITTED';
  const query = useList<ProviderApplication>('/admin/provider-applications', { status });
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.staff/applications')}</h1>
      <StatusFilter of="application" statuses={statuses} current={status} />
      <List query={query} empty={t('staff.empty')}>
        {(application) => (
          <div className="relative flex flex-wrap items-center justify-between gap-x-6 gap-y-1">
            <div>
              <h2 className="text-lg">
                <Link className="after:absolute after:inset-0 hover:text-sea" to={application.id}><bdi>{application.provider.businessName}</bdi></Link>
              </h2>
              {application.purpose === 'STAYS' && <p className="font-medium">{t('stays.title')}</p>}
              {application.submittedAt && <p className="text-muted">{t('staff.submitted', { date: formatDateTime(application.submittedAt, language) })}</p>}
            </div>
            {application.provider.status === 'SUSPENDED'
              ? <Status of="provider" value="SUSPENDED" /> : <Status of="application" value={application.status} />}
          </div>
        )}
      </List>
    </>
  );
}

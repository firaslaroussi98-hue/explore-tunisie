import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import type { Partner } from '@shared/api/types';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { Status } from '../components/Status';
import { StatusFilter } from '../components/StatusFilter';
import { useList } from '../lib/useList';

const statuses = ['SUBMITTED', 'ACTIVE', 'SUSPENDED', 'REFUSED'];

export function StaffPartnersPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const [search] = useSearchParams();
  const wanted = search.get('status') ?? '';
  const status = statuses.includes(wanted) ? wanted : 'SUBMITTED';
  const query = useList<Partner>('/admin/partners', { status });
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.staff/partners')}</h1>
      <StatusFilter of="partner" statuses={statuses} current={status} />
      <List query={query} empty={t('staffPartner.empty')}>
        {(partner) => (
          <div className="relative flex flex-wrap items-center justify-between gap-x-6 gap-y-1">
            <div>
              <h2 className="text-lg"><Link className="after:absolute after:inset-0 hover:text-sea" to={partner.id}><bdi>{partner.name}</bdi></Link></h2>
              <p className="text-muted">{t('staff.submitted', { date: formatDateTime(partner.submittedAt, language) })}</p>
            </div>
            <Status of="partner" value={partner.status} />
          </div>
        )}
      </List>
    </>
  );
}

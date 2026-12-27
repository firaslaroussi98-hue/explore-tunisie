import { useMutation } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { api } from '@shared/api/client';
import type { NameProposal } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { useList } from '../lib/useList';

/** A provider was checked under a name. Travelers see another one only once somebody of the team has read it. */
export function NamesPage() {
  const { t } = useTranslation();
  const query = useList<NameProposal>('/admin/provider-names');
  return (
    <>
      <h1 className="mb-4 text-4xl">{t('nav.staff/names')}</h1>
      <p className="mb-6 max-w-prose">{t('names.hint')}</p>
      <List query={query} empty={t('names.empty')} keyOf={({ providerId }) => providerId}>{(proposal) => <Proposal proposal={proposal} />}</List>
    </>
  );
}

function Proposal({ proposal: { providerId, name, proposedName, proposedAt } }: { proposal: NameProposal }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const decide = useMutation({
    // With the name that was read: another one that arrived meanwhile is not decided.
    mutationFn: ({ decision, reason }: { decision: 'accept' | 'refuse'; reason?: string }) =>
      api(`/admin/providers/${providerId}/name/${decision}`, { method: 'POST', body: JSON.stringify({ name: proposedName, reason }) }),
  });
  return (
    <article className="space-y-3">
      <h2 className="text-xl"><bdi>{proposedName}</bdi></h2>
      <p>{t('names.now')} <a className="text-sea underline" href={`/${language}/providers/${providerId}`}><bdi>{name}</bdi></a></p>
      <p className="text-sm text-muted">{t('staff.submitted', { date: formatDateTime(proposedAt, language) })}</p>
      <div className="flex flex-wrap gap-3">
        <button type="button" className="button" disabled={decide.isPending} onClick={() => decide.mutate({ decision: 'accept' })}>{t('staff.approve')}</button>
        <ReasonDialog action={t('staff.reject')} hint={t('staff.reasonProvider')} disabled={decide.isPending} onConfirm={(reason) => decide.mutate({ decision: 'refuse', reason })} />
      </div>
      <Failure error={decide.error} />
    </article>
  );
}

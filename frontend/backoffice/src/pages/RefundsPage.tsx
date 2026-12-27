import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { Refund } from '@shared/api/types';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { formatDateTime, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { MoneyLine } from '../components/MoneyLine';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { Status } from '../components/Status';
import { StatusFilter } from '../components/StatusFilter';
import { useList } from '../lib/useList';

const path = '/admin/refunds';
const statuses = ['TO_HANDLE', 'ON_THE_WAY', 'COMPLETED'];

export function RefundsPage() {
  const { t } = useTranslation();
  const [search] = useSearchParams();
  const wanted = search.get('status') ?? '';
  const status = statuses.includes(wanted) ? wanted : 'TO_HANDLE';
  const query = useList<Refund>(path, { status });
  return (
    <>
      <h1 className="mb-4 text-4xl">{t('nav.finance/refunds')}</h1>
      <p className="mb-6 max-w-prose">{t('finance.refundsHint')}</p>
      <StatusFilter of="refunds" statuses={statuses} current={status} />
      <List query={query} empty={t('finance.noRefunds')}>{(refund) => <Line refund={refund} />}</List>
    </>
  );
}

function Line({ refund }: { refund: Refund }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const act = useMutation({
    mutationFn: (note: string | null) => api(`${path}/${refund.id}/${note === null ? 'send-again' : 'complete'}`,
      { method: 'POST', ...(note === null ? {} : { body: JSON.stringify({ note }) }) }),
    onSettled: () => queries.invalidateQueries({ queryKey: [path] }),
  });
  const needsDecision = refund.status === 'FAILED' || refund.status === 'MANUAL_REQUIRED';
  return (
    <MoneyLine of={refund} state={<Status of="refund" value={refund.byHand && needsDecision ? 'BY_HAND' : refund.status} />} reason={<>
      <p>{t(`finance.reason.${refund.reason}`)}</p>
      {refund.amount < refund.paidAmount && <p>{t('finance.partOf', { paid: formatMoney(refund.paidAmount, refund.currency, language) })}</p>}
      {refund.byHand && needsDecision && <p className="mt-2 max-w-prose">{t('finance.byHand')}</p>}
    </>} dates={[
      t('finance.requested', { date: formatDateTime(refund.requestedAt, language) }),
      ...(refund.completedAt ? [t('finance.completed', { date: formatDateTime(refund.completedAt, language) })] : []),
    ]}>
      {needsDecision && (
        <>
          {!refund.byHand && <ConfirmDialog action={t('finance.sendAgain')} question={t('finance.sendAgainHint')} disabled={act.isPending} onConfirm={() => act.mutate(null)} />}
          <ReasonDialog action={t('finance.done')} hint={t('finance.note')} maxLength={500} disabled={act.isPending} onConfirm={(note) => act.mutate(note)} />
        </>
      )}
      <Failure error={act.error} />
    </MoneyLine>
  );
}

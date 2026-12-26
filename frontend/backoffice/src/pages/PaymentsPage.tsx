import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { api } from '@shared/api/client';
import type { PaymentToCheck } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { MoneyLine } from '../components/MoneyLine';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { useList } from '../lib/useList';

const path = '/admin/payments/to-check';

export function PaymentsPage() {
  const { t } = useTranslation();
  const query = useList<PaymentToCheck>(path);
  return (
    <>
      <h1 className="mb-4 text-4xl">{t('nav.finance/payments')}</h1>
      <p className="mb-6 max-w-prose">{t('finance.paymentsHint')}</p>
      <List query={query} empty={t('finance.noPayments')}>{(payment) => <Line payment={payment} />}</List>
    </>
  );
}

function Line({ payment }: { payment: PaymentToCheck }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const act = useMutation({
    mutationFn: (note: string | null) => api(`${path}/${payment.id}/${note === null ? 'check' : 'close'}`,
      { method: 'POST', ...(note === null ? {} : { body: JSON.stringify({ note }) }) }),
    onSettled: () => queries.invalidateQueries({ queryKey: [path] }),
  });
  return (
    <MoneyLine of={payment} state={null} reason={t(`finance.problem.${payment.problem}`)} dates={[
      t('finance.started', { date: formatDateTime(payment.createdAt, language) }),
      ...(payment.lastCheckedAt ? [t('finance.asked', { date: formatDateTime(payment.lastCheckedAt, language) })] : []),
    ]}>
      <button type="button" className="button" disabled={act.isPending} onClick={() => act.mutate(null)}>{t('finance.ask')}</button>
      <ReasonDialog action={t('finance.close')} hint={t('finance.note')} maxLength={500} disabled={act.isPending} onConfirm={(note) => act.mutate(note)} />
      <Failure error={act.error} />
    </MoneyLine>
  );
}

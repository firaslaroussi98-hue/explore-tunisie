import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';
import { api, ApiError } from '@shared/api/client';
import type { OpenedPayoutAccount, Owed } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { formatMoney, parseDinars } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { useSession } from '@shared/useSession';
import { EarningsLines } from '../components/EarningsLines';
import { Loaded } from '../components/Loaded';
import { payees, type Payees } from '../lib/payees';
import { ReasonDialog } from '@shared/components/ReasonDialog';

/** What the site owes a provider or a hotel. */
export function PayoutPage({ of }: { of: Payees }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const { id = '' } = useParams();
  const { api: list, page } = payees[of];
  const path = `${list}/${encodeURIComponent(id)}`;
  const query = useQuery({ queryKey: [path], queryFn: () => api<Owed>(path) });
  const refresh = () => Promise.all([path, `${path}/entries`, list].map((key) => queries.invalidateQueries({ queryKey: [key] })));
  const reverse = useMutation({
    mutationFn: ({ entry, note }: { entry: string; note: string }) => api(`${list}/payouts/${entry}/reversal`, { method: 'POST', body: JSON.stringify({ note }) }),
    onSettled: refresh,
  });
  return (
    <div className="max-w-3xl">
      <p className="mb-4"><Link className="text-sea underline" to={`/${language}/${page}`}>{t(`nav.${page}`)}</Link></p>
      <Loaded query={query}>
        {(payee) => (
          <>
            <h1 className="text-4xl"><bdi>{payee.businessName ?? payee.name ?? t('payouts.noName')}</bdi></h1>
            <p dir="ltr" className="mt-1 text-sm break-all text-muted rtl:text-right">{payee.id}</p>
            <p className="mt-4 text-2xl tabular-nums">{t('payouts.owed', { amount: formatMoney(payee.balance, payee.currency, language) })}</p>
            {payee.balance > 0 && <Payout path={path} accountDigits={payee.accountDigits} onDone={refresh} />}
          </>
        )}
      </Loaded>
      <Failure error={reverse.error} />
      <EarningsLines path={`${path}/entries`} action={(line) => line.type === 'PAYOUT' && !line.reversed && (
        <ReasonDialog action={t('payouts.reverse')} hint={t('payouts.reverseNote')} maxLength={500} disabled={reverse.isPending} onConfirm={(note) => reverse.mutate({ entry: line.id, note })} />
      )} />
    </div>
  );
}

function Payout({ path, accountDigits, onDone }: { path: string; accountDigits: string | undefined; onDone: () => Promise<unknown> }) {
  const { t } = useTranslation();
  const isFinance = useSession().data?.roles.includes('FINANCE');
  // Kept only while the page is open. Each opening is in the audit log.
  const [account, setAccount] = useState<OpenedPayoutAccount | null>(null);
  const opening = useMutation({
    gcTime: 0,
    mutationFn: () => api<OpenedPayoutAccount>(`${path}/payout-account/opening`, { method: 'POST' }),
    onSuccess: setAccount,
  });
  const [typed, setTyped] = useState({ amount: '', note: '' });
  // One key for one transfer: pressing twice, or again after a lost answer, writes it down once.
  const [key, setKey] = useState(() => crypto.randomUUID());
  const pay = useMutation({
    mutationFn: (amount: number) => api(`${path}/payouts`,
      { method: 'POST', headers: { 'Idempotency-Key': key }, body: JSON.stringify({ amount, note: typed.note.trim(), accountVersion: account?.version }) }),
    onSuccess: () => {
      setTyped({ amount: '', note: '' });
      setKey(crypto.randomUUID());
    },
    onError: (error) => {
      if (error instanceof ApiError && error.code === 'IDEMPOTENCY_KEY_REUSED') setKey(crypto.randomUUID());
      if (error instanceof ApiError && error.code === 'PAYOUT_ACCOUNT_CHANGED') setAccount(null);
    },
    onSettled: onDone,
  });
  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    const amount = parseDinars(typed.amount);
    if (amount && typed.note.trim()) pay.mutate(amount);
  };
  return (
    <form onSubmit={onSubmit} className="mt-8 max-w-xl space-y-4">
      <h2 className="text-2xl">{t('payouts.record')}</h2>
      {!accountDigits && <p className="border-s-4 border-sun ps-4">{t('payouts.noAccount')}</p>}
      {accountDigits && !account && (
        <>
          <p>{t('payouts.account')} <span dir="ltr">•••• {accountDigits}</span></p>
          {isFinance && <button type="button" className="button-quiet" disabled={opening.isPending} onClick={() => opening.mutate()}>{t('payouts.open')}</button>}
          <p className="text-sm text-muted">{t(isFinance ? 'payouts.openHint' : 'payouts.financeOnly')}</p>
        </>
      )}
      {account && (
        <dl className="space-y-3 border-s-4 border-line ps-4">
          <div><dt className="text-sm text-muted">{t('bank.holder')}</dt><dd className="text-lg"><bdi>{account.holder}</bdi></dd></div>
          <div><dt className="text-sm text-muted">IBAN</dt><dd dir="ltr" className="text-lg break-words tabular-nums rtl:text-right">{account.iban.replace(/(.{4})(?=.)/g, '$1 ')}</dd></div>
        </dl>
      )}
      <Failure error={opening.error} />
      <label className="block"><span className="mb-1 block">{t('payouts.amount')}</span>
        <input inputMode="decimal" dir="ltr" required pattern="\d{1,6}([.,]\d{1,3})?" title={t('activity.priceFormat')} value={typed.amount}
               onChange={(event) => setTyped({ ...typed, amount: event.target.value })} className="input" />
      </label>
      <label className="block"><span className="mb-1 block">{t('payouts.note')}</span>
        <input required maxLength={500} dir="auto" value={typed.note} onChange={(event) => setTyped({ ...typed, note: event.target.value })} className="input" />
      </label>
      <button className="button" disabled={pay.isPending}>{t('payouts.record')}</button>
      <Failure error={pay.error} />
    </form>
  );
}

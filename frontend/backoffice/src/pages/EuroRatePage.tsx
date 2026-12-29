import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { api, ApiError } from '@shared/api/client';
import type { EuroRate } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { formatDateTime, formatEuros, formatMoney, parseDinars } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { useSession } from '@shared/useSession';
import { List } from '../components/List';
import { useList } from '../lib/useList';

const path = '/admin/euro-rates';
const example = 100_000;

/** Travelers see "about €30" beside a price in dinars. Nothing is ever paid with this rate. */
export function EuroRatePage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const isFinance = useSession().data?.roles.includes('FINANCE');
  const query = useList<Required<EuroRate>>(path, {});
  return (
    <div className="max-w-3xl">
      <h1 className="mb-4 text-4xl">{t('nav.finance/euro')}</h1>
      <p className="mb-6 max-w-prose">{t('euro.hint')}</p>
      {isFinance ? <NewRate /> : <p className="mb-8 border-s-4 border-line ps-4">{t('euro.financeOnly')}</p>}
      <h2 className="mb-4 text-2xl">{t('euro.entered')}</h2>
      <List query={query} empty={t('euro.none')} keyOf={(rate) => rate.enteredAt}>
        {(rate) => (
          <>
            <p className="text-lg font-medium tabular-nums">{t('euro.costs', { amount: formatMoney(rate.millimesPerEuro, 'TND', language) })}</p>
            <p className="text-sm text-muted">{t('euro.since', { date: formatDateTime(rate.enteredAt, language) })} · {t('euro.until', { date: formatDateTime(rate.validUntil, language) })}</p>
          </>
        )}
      </List>
    </div>
  );
}

function NewRate() {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const [typed, setTyped] = useState('');
  const enter = useMutation({
    mutationFn: (body: { millimesPerEuro: number; confirmed: boolean }) => api(path, { method: 'POST', body: JSON.stringify(body) }),
    onSuccess: () => { setTyped(''); return queries.invalidateQueries({ queryKey: [path] }); },
  });
  const rate = parseDinars(typed);
  const possible = rate !== null && rate >= 1000 && rate <= 9999;
  const previous = enter.error instanceof ApiError && enter.error.code === 'EURO_RATE_UNUSUAL' ? Number(enter.error.facts.previous) : null;
  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    if (possible) enter.mutate({ millimesPerEuro: rate, confirmed: previous !== null });
  };
  return (
    <form onSubmit={onSubmit} className="mb-12 max-w-xl space-y-4">
      <label className="block"><span className="mb-1 block">{t('euro.price')}</span>
        {/* Another number needs another look. */}
        <input inputMode="decimal" dir="ltr" required pattern="[1-9]([.,]\d{1,3})?" title={t('euro.format')} value={typed}
               onChange={(event) => { setTyped(event.target.value); enter.reset(); }} className="input" />
      </label>
      <p role="status" className="text-sm text-muted">{possible && t('euro.example', { dinars: formatMoney(example, 'TND', language), euros: formatEuros(example, rate, language) })}</p>
      {previous !== null
        ? <p role="alert" className="border-s-4 border-sun ps-4">{t('euro.unusual', { amount: formatMoney(previous, 'TND', language) })}</p>
        : <Failure error={enter.error} />}
      <button className="button" disabled={enter.isPending}>{t(previous !== null ? 'euro.confirm' : 'euro.save')}</button>
    </form>
  );
}

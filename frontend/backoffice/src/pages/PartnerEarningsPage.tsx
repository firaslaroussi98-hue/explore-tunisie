import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { PartnerEarnings, PartnerMonths } from '@shared/api/types';
import { dayOf, formatMoney, formatMonth } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { BankDetails } from '../components/BankDetails';
import { EarningsLines } from '../components/EarningsLines';
import { Loaded } from '../components/Loaded';
import { addMonths, monthOr } from '../lib/month';

const path = '/partner/earnings';
const shown = 6;

/** What a hotel earned. Travelers were told that it sees the activity, the month and its share, and nothing else. */
export function PartnerEarningsPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useQuery({ queryKey: [path], queryFn: () => api<PartnerEarnings>(path) });
  return (
    <div className="max-w-3xl">
      <h1 className="mb-6 text-4xl">{t('nav.partner/earnings')}</h1>
      <Loaded query={query}>
        {({ balance, currency }) => <p>{t('earnings.balance')}<strong className="mt-1 block text-4xl font-semibold tabular-nums">{formatMoney(balance, currency, language)}</strong></p>}
      </Loaded>
      <p className="mt-4 max-w-prose">{t('partner.earningsHint')}</p>
      <Months />
      <BankDetails path="/partner/payout-account" page="partner/earnings" />
      <EarningsLines path={`${path}/entries`} />
    </div>
  );
}

function Months() {
  const { t } = useTranslation();
  const language = useLanguage();
  const [search] = useSearchParams();
  const [current] = useState(() => dayOf(Date.now()).slice(0, 7));
  const last = monthOr(search.get('until'), current);
  const first = addMonths(last, 1 - shown);
  const range = `from=${first}&to=${last}`;
  const query = useQuery({ queryKey: [`${path}/months`, range], queryFn: () => api<PartnerMonths>(`${path}/months?${range}`) });
  return (
    <section className="mt-12">
      <h2 className="mb-4 text-2xl">{t('partner.months')}</h2>
      <p className="mb-6 max-w-prose text-muted">{t('partner.monthsHint')}</p>
      <nav className="mb-6 flex flex-wrap items-center gap-3" aria-label={t('overview.period')}>
        <Link className="button-quiet" preventScrollReset to={`?until=${addMonths(last, -shown)}`}>{t('common.previous')}</Link>
        <h3 className="order-first w-full sm:order-none sm:w-auto" aria-live="polite">{formatMonth(first, language)} – {formatMonth(last, language)}</h3>
        <Link className="button-quiet" preventScrollReset to={`?until=${addMonths(last, shown)}`}>{t('common.next')}</Link>
      </nav>
      <Loaded query={query}>
        {({ currency, months }) => (
          <ol className="divide-y divide-line border-y border-line">
            {Array.from({ length: shown }, (_, index) => addMonths(last, -index)).map((month) => {
              const activities = months.filter((one) => one.month === month);
              return (
                <li key={month} className="space-y-1 py-3">
                  <h4 className="font-medium first-letter:uppercase">{formatMonth(month, language)}</h4>
                  {activities.length === 0 && <p className="text-muted">{t('partner.nothing')}</p>}
                  {activities.map(({ activityId, activityTitle, earned }) => (
                    <p key={activityId} className="flex flex-wrap justify-between gap-x-6"><bdi>{activityTitle}</bdi><span className="tabular-nums">{formatMoney(earned, currency, language)}</span></p>
                  ))}
                  {activities.length > 1 && <p className="font-medium">{t('partner.total', { amount: formatMoney(activities.reduce((sum, one) => sum + one.earned, 0), currency, language) })}</p>}
                </li>
              );
            })}
          </ol>
        )}
      </Loaded>
    </section>
  );
}

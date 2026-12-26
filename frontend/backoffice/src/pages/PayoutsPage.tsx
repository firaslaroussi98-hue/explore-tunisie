import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { Earnings } from '@shared/api/types';
import { formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { useList } from '../lib/useList';

export function PayoutsPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useList<Earnings>('/admin/earnings');
  return (
    <>
      <h1 className="mb-4 text-4xl">{t('nav.finance/earnings')}</h1>
      <p className="mb-6 max-w-prose">{t('payouts.hint')}</p>
      <List query={query} empty={t('payouts.empty')}>
        {(provider) => (
          <div className="flex flex-wrap items-baseline justify-between gap-x-6 gap-y-1">
            <h2 className="text-xl"><Link className="inline-flex min-h-11 items-center underline-offset-4 hover:underline" to={`/${language}/finance/earnings/${provider.id}`}><bdi>{provider.businessName ?? t('payouts.noName')}</bdi></Link></h2>
            <p className="tabular-nums">{t('payouts.owed', { amount: formatMoney(provider.balance, provider.currency, language) })}</p>
          </div>
        )}
      </List>
    </>
  );
}

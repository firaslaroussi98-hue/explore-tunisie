import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { Owed } from '@shared/api/types';
import { formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { payees, type Payees } from '../lib/payees';
import { useList } from '../lib/useList';

export function PayoutsPage({ of }: { of: Payees }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { api, page } = payees[of];
  const query = useList<Owed>(api);
  return (
    <>
      <h1 className="mb-4 text-4xl">{t(`nav.${page}`)}</h1>
      <p className="mb-6 max-w-prose">{t(`payouts.${of}.hint`)}</p>
      <List query={query} empty={t(`payouts.${of}.empty`)}>
        {(payee) => (
          <div className="flex flex-wrap items-baseline justify-between gap-x-6 gap-y-1">
            <h2 className="text-xl"><Link className="inline-flex min-h-11 items-center underline-offset-4 hover:underline" to={`/${language}/${page}/${payee.id}`}><bdi>{payee.businessName ?? payee.name ?? t('payouts.noName')}</bdi></Link></h2>
            <p className="tabular-nums">{t('payouts.owed', { amount: formatMoney(payee.balance, payee.currency, language) })}</p>
          </div>
        )}
      </List>
    </>
  );
}

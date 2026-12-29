import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { api } from '@shared/api/client';
import type { Earnings } from '@shared/api/types';
import { formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { BankDetails } from '../components/BankDetails';
import { EarningsLines } from '../components/EarningsLines';
import { Loaded } from '../components/Loaded';
import { Statement } from '../components/Statement';

const path = '/provider/earnings';

export function EarningsPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useQuery({ queryKey: [path], queryFn: () => api<Earnings>(path) });
  return (
    <div className="max-w-3xl">
      <h1 className="mb-6 text-4xl">{t('nav.earnings')}</h1>
      <Loaded query={query}>
        {({ balance, currency }) => <p>{t('earnings.balance')}<strong className="mt-1 block text-4xl font-semibold tabular-nums">{formatMoney(balance, currency, language)}</strong></p>}
      </Loaded>
      <p className="mt-4 max-w-prose">{t('earnings.hint')}</p>
      <BankDetails path="/provider/payout-account" page="earnings" />
      <Statement />
      <EarningsLines path={`${path}/entries`} />
    </div>
  );
}

import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

interface Props {
  of: { bookingId: string; amount: number; currency: string; provider: string; providerReference?: string };
  state: ReactNode;
  reason: ReactNode;
  /** Texts about what happened when. */
  dates: string[];
  children: ReactNode;
}

/** One payment or refund for finance: enough to find it at the payment partner, and nothing about who paid. */
export function MoneyLine({ of, state, reason, dates, children }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <div className="space-y-3">
      <h2 className="flex flex-wrap items-center gap-3 text-xl">{formatMoney(of.amount, of.currency, language)} {state}</h2>
      <div>{reason}</div>
      <dl className="grid gap-x-8 gap-y-2 text-sm sm:grid-cols-2">
        <div><dt className="text-muted">{t('finance.booking')}</dt><dd dir="ltr" className="break-all rtl:text-right">{of.bookingId}</dd></div>
        <div>
          <dt className="text-muted">{t('finance.reference', { provider: of.provider })}</dt>
          <dd className="break-all">{of.providerReference ? <bdi>{of.providerReference}</bdi> : t('finance.none')}</dd>
        </div>
      </dl>
      <p className="text-sm text-muted">{dates.join(' · ')}</p>
      <div className="flex flex-wrap gap-3">{children}</div>
    </div>
  );
}

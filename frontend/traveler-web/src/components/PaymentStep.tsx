import { useMutation } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import type { Step } from '@/lib/payment';
import { api } from '@shared/api/client';
import type { Payment } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { formatDate, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

interface Props {
  step: Step;
  payment: Payment | undefined;
  /** The payment service does not answer. */
  failed: boolean;
  /** By the clock of this device, which may be wrong: it hides a text, never the button. */
  over: boolean;
  onChange: () => void;
}

/** Card details are typed on the page of the payment company, never here. */
export function PaymentStep({ step, payment, failed, over, onChange }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const start = useMutation({
    mutationFn: (id: string) => api<{ checkoutUrl: string }>(`/payments/${id}/checkout`, { method: 'POST', body: JSON.stringify({ language }) }),
    onSuccess: ({ checkoutUrl }) => window.location.assign(checkoutUrl),
    onError: onChange,
  });
  if (step === 'done') return null;
  if (step === 'unavailable') return <p className="mt-2">{t('booking.noPayment')}</p>;
  const canPay = payment?.available && (step === 'open' || step === 'failed' || step === 'unclear' && payment.lastAttempt !== 'CREATED');
  return (
    <>
      {!(over && (step === 'failed' || step === 'open')) && (
        <p role={step === 'failed' ? 'alert' : 'status'} className="mt-2">{step === 'preparing' && failed ? t('error.unavailable') : t(`payment.${step}`)}</p>
      )}
      {canPay && (
        <button type="button" className="button mt-4" disabled={start.isPending} onClick={() => start.mutate(payment.id)}>
          {step === 'unclear' ? t('payment.continue') : t('payment.pay', { amount: formatMoney(payment.amount, payment.currency, language) })}
        </button>
      )}
      <Failure error={start.error} />
    </>
  );
}

export function Refunds({ of }: { of: Payment | undefined }) {
  const { t } = useTranslation();
  const language = useLanguage();
  if (!of?.refunds.length) return null;
  return (
    <section className="bg-surf p-7">
      <h3 className="text-xl">{t('payment.refund')}</h3>
      <ul className="mt-2 space-y-2">
        {of.refunds.map((refund) => (
          <li key={refund.requestedAt}>
            {t(`payment.reason.${refund.reason}`)}{' '}
            {t(refund.completedAt ? 'payment.refunded' : refund.amount < of.amount ? 'payment.refundingPart' : 'payment.refunding', {
              amount: formatMoney(refund.amount, refund.currency, language),
              paid: formatMoney(of.amount, of.currency, language),
              date: refund.completedAt && formatDate(refund.completedAt, language),
            })}
          </li>
        ))}
      </ul>
    </section>
  );
}

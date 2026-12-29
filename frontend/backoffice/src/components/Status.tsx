import { useTranslation } from 'react-i18next';

const good = ['APPROVED', 'ACTIVE', 'READY', 'PUBLISHED', 'CONFIRMED', 'COMPLETED', 'OPEN'];
const bad = ['REJECTED', 'REFUSED', 'SUSPENDED', 'CANCELLED', 'EXPIRED', 'NO_SHOW', 'FAILED', 'MANUAL_REQUIRED', 'BLOCKED', 'CLOSED'];

/** The words carry the meaning; the colour only repeats it. */
export function Status({ of, value }: { of: 'application' | 'provider' | 'partner' | 'document' | 'activity' | 'change' | 'booking' | 'session' | 'refund' | 'reply' | 'account'; value: string | undefined }) {
  const { t } = useTranslation();
  if (!value) return null;
  const colour = good.includes(value) ? 'bg-emerald-100 text-emerald-900' : bad.includes(value) ? 'bg-red-100 text-red-900' : 'bg-amber-100 text-amber-900';
  return <span className={`inline-block rounded px-2 text-sm font-normal ${colour}`}>{t(`status.${of}.${value}`)}</span>;
}

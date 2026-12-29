import { useTranslation } from 'react-i18next';
import { useRouteLoaderData } from 'react-router';
import type { loader } from '@/routes/language-layout';
import { formatEuros } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

/** "about €30" beside a price. Nothing while finance has given no rate of the last two weeks: everything is paid in dinars. */
export function Euros({ of, note = false, className }: { of: number; note?: boolean; className?: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const rate = useRouteLoaderData<typeof loader>('routes/language-layout')?.euroRate;
  if (!rate) return null;
  return <span className={className}>{t(note ? 'euros.note' : 'euros.about', { amount: formatEuros(of, rate, language) })}</span>;
}

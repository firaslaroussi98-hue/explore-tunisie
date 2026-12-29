import { useTranslation } from 'react-i18next';
import { LegalPage } from '@/components/LegalPage';
import { createI18n } from '@/i18n';
import { terms } from '@/legal/terms';
import { legalTextsApproved, owner } from '@/lib/owner.server';
import { pageMeta } from '@/lib/pageMeta';
import { loadOrNull } from '@shared/api/client';
import { cancellationText, type CancellationRules } from '@shared/cancellation';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/terms';

export async function loader() {
  return { owner: owner().name, approved: legalTextsApproved(), rules: await loadOrNull<CancellationRules>('/cancellation-policies') };
}

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return pageMeta({ title: createI18n(language, '').t('legal.terms'), pathname: location.pathname, site: matches[0].loaderData });
}

export default function Terms({ loaderData: { owner, approved, rules } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  return <LegalPage title={t('legal.terms')} parts={terms[language]} owner={owner} approved={approved} rules={rules?.map(({ policy, steps }) => `${policy === 'TRIP' ? `${t('trip.rule')} ` : ''}${cancellationText(steps, language)}`)} />;
}

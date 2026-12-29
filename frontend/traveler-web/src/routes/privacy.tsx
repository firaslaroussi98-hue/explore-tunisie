import { useTranslation } from 'react-i18next';
import { HotelNote } from '@/components/Hotel';
import { LegalPage } from '@/components/LegalPage';
import { createI18n } from '@/i18n';
import { privacy } from '@/legal/privacy';
import { legalTextsApproved, owner } from '@/lib/owner.server';
import { pageMeta } from '@/lib/pageMeta';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/privacy';

export const loader = () => ({ owner: owner().name, approved: legalTextsApproved() });

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return pageMeta({ title: createI18n(language, '').t('legal.privacy'), pathname: location.pathname, site: matches[0].loaderData });
}

export default function Privacy({ loaderData: { owner, approved } }: Route.ComponentProps) {
  const { t } = useTranslation();
  return <LegalPage title={t('legal.privacy')} parts={privacy[useLanguage()]} owner={owner} approved={approved}><HotelNote className="mt-10" /></LegalPage>;
}

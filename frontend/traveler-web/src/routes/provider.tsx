import { useTranslation } from 'react-i18next';
import { loadOrFail } from '@shared/api/client';
import type { PublicProvider } from '@shared/api/types';
import { formatDate } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { pageMeta } from '@/lib/pageMeta';
import type { Route } from './+types/provider';

export function loader({ params }: Route.LoaderArgs) {
  return loadOrFail<PublicProvider>(`/providers/${encodeURIComponent(params.id)}`);
}

export function meta({ loaderData, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  return pageMeta({
    title: loaderData.businessName, description: loaderData.description?.slice(0, 160), pathname: location.pathname, site: matches[0].loaderData,
  });
}

export default function Provider({ loaderData: provider }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <article className="page max-w-3xl py-10">
      <h1 className="text-4xl"><bdi>{provider.businessName}</bdi></h1>
      <p className="my-6 border-y border-line py-4 text-muted">
        {t('provider.since', { date: formatDate(provider.memberSince, language) })} · {t('provider.verified')}
      </p>
      {provider.description
        ? <><p className="text-sm text-muted">{t('common.original')}</p><p className="whitespace-pre-line" dir="auto">{provider.description}</p></>
        : <p className="text-muted">{t('provider.noText')}</p>}
    </article>
  );
}

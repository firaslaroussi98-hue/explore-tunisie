import { useTranslation } from 'react-i18next';
import { useRevalidator } from 'react-router';
import { ActivityList } from '@/components/ActivityList';
import { Coast } from '@/components/Coast';
import { Notice } from '@shared/components/Notice';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import type { ActivitySummary, Destination as DestinationData, Page } from '@shared/api/types';
import { pageMeta } from '@/lib/pageMeta';
import { useLanguage } from '@shared/useLanguage';
import { nameOf, summaryOf } from '@shared/names';
import type { Route } from './+types/destination';

export async function loader({ params }: Route.LoaderArgs) {
  const destination = await loadOrFail<DestinationData>(`/destinations/${encodeURIComponent(params.slug)}`);
  const activities = await loadOrNull<Page<ActivitySummary>>(`/activities?destinationId=${destination.id}&size=12`);
  return { destination, activities };
}

export function meta({ loaderData, params, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return pageMeta({
    title: nameOf(loaderData.destination, language),
    description: summaryOf(loaderData.destination, language),
    pathname: location.pathname,
    site: matches[0].loaderData,
  });
}

export default function Destination({ loaderData: { destination, activities } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { revalidate } = useRevalidator();
  const { latitude, longitude, region } = destination;
  return (
    <>
      <section className="grid bg-deep text-white md:grid-cols-2">
        <div className="flex flex-col justify-end gap-5 px-5 py-12 md:py-24 md:ps-[max(1.25rem,calc((100vw-64rem)/2+1.25rem))] md:pe-10">
          <h1 className="text-5xl lg:text-6xl">{nameOf(destination, language)}</h1>
          <p className="max-w-md text-lg text-white/90">{summaryOf(destination, language)}</p>
          <dl className="flex flex-wrap gap-x-10 gap-y-3 text-sm">
            {region && <div><dt className="text-white/75">{t('destination.region')}</dt><dd>{region}</dd></div>}
            {latitude != null && longitude != null && (
              <div>
                <dt className="text-white/75">{t('destination.position')}</dt>
                <dd><bdi dir="ltr">{latitude.toFixed(3)}° N, {longitude.toFixed(3)}° E</bdi></dd>
              </div>
            )}
          </dl>
        </div>
        <Coast className="h-64 w-full md:h-full" />
      </section>
      <section className="page py-12">
        <h2 className="mb-6 text-2xl">{t('destination.activities')}</h2>
        {activities === null
          ? <Notice onRetry={() => void revalidate()}>{t('error.unavailable')}</Notice>
          : activities.items.length === 0
            ? <Notice>{t('destination.noActivities')}</Notice>
            : <ActivityList activities={activities.items} />}
      </section>
    </>
  );
}

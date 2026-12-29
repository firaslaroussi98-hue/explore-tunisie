import { useTranslation } from 'react-i18next';
import { Link, useRevalidator } from 'react-router';
import { ActivityGrid } from '@/components/ActivityTile';
import { Hero, heroPhoto, heroSizes, overPhoto } from '@/components/Hero';
import { PlacePhoto } from '@/components/PlacePhoto';
import { PlaceGrid } from '@/components/PlaceTile';
import { pageMeta } from '@/lib/pageMeta';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import type { ActivitySummary, Destination, Page, Region as RegionData } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { nameOf, summaryOf } from '@shared/names';
import { picturesOf } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/region';

export const handle = overPhoto;

export async function loader({ params }: Route.LoaderArgs) {
  const region = await loadOrFail<RegionData>(`/regions/${encodeURIComponent(params.slug)}`);
  const [destinations, activities] = await Promise.all([
    loadOrNull<Destination[]>('/destinations'), loadOrNull<Page<ActivitySummary>>(`/activities?regionId=${region.id}&size=12`),
  ]);
  return { region, destinations: destinations?.filter(({ regionId }) => regionId === region.id) ?? null, activities };
}

/** A region has no photos of its own: it borrows the cover of its first destination that has one. */
const coverOf = (destinations: Destination[] | null) => destinations?.map((destination) => picturesOf(destination).cover).find(Boolean);

export function meta({ loaderData, params, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  const { region, destinations } = loaderData;
  const [name, description] = [nameOf(region, language), summaryOf(region, language)];
  return pageMeta({
    title: name, description, image: coverOf(destinations)?.src,
    data: { '@type': 'TouristDestination', name, description, address: { '@type': 'PostalAddress', addressCountry: 'TN' } },
    pathname: location.pathname, site: matches[0].loaderData,
  });
}

export default function Region({ loaderData: { region, destinations, activities } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { revalidate } = useRevalidator();
  const cover = coverOf(destinations);
  const all = `/${language}/activities?region=${region.slug}`;
  const failed = <Notice onRetry={() => void revalidate()}>{t('error.unavailable')}</Notice>;
  return (
    <>
      <Hero photo={cover && <PlacePhoto picture={cover} sizes={heroSizes(74)} className={heroPhoto} first />}>
        <h1 className="display text-[clamp(2.5rem,8vw,6rem)]">{nameOf(region, language)}</h1>
        <p className="mt-5 max-w-xl text-lg">{summaryOf(region, language)}</p>
      </Hero>
      <section className="page py-14 sm:py-24">
        <h2 className="display mb-8 text-3xl sm:text-5xl">{t('region.activities')}</h2>
        {activities === null && failed}
        {activities && activities.items.length > 0 && <ActivityGrid activities={activities.items} />}
        <p className="mt-12 flex flex-wrap gap-3">
          {activities && activities.totalPages > 1 && <Link className="button min-h-12" to={all}>{t('activities.showAll')}</Link>}
          <Link className="button-quiet min-h-12" to={`${all}&map=1`}>{t('region.map')}</Link>
        </p>
      </section>
      {/* Its only destination may have ended while its activities go on. */}
      {destinations?.length !== 0 && (
        <section className="page pb-14 sm:pb-24">
          <h2 className="display mb-8 text-3xl sm:text-5xl">{t('region.destinations')}</h2>
          {destinations === null ? failed : <PlaceGrid destinations={destinations} />}
        </section>
      )}
    </>
  );
}

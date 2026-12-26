import { useTranslation } from 'react-i18next';
import { Link, useRevalidator } from 'react-router';
import { ActivityChart } from '@/components/ActivityChart';
import { ActivityGrid } from '@/components/ActivityTile';
import { Hero, heroPhoto, heroSizes, overPhoto } from '@/components/Hero';
import { PlacePhoto } from '@/components/PlacePhoto';
import { pageMeta } from '@/lib/pageMeta';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import type { ActivitySummary, Destination as DestinationData, Page } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { nameOf, summaryOf } from '@shared/names';
import { placeOf } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/destination';

export const handle = overPhoto;

export async function loader({ params }: Route.LoaderArgs) {
  const destination = await loadOrFail<DestinationData>(`/destinations/${encodeURIComponent(params.slug)}`);
  const activities = await loadOrNull<Page<ActivitySummary>>(`/activities?destinationId=${destination.id}&size=12`);
  return { destination, activities };
}

export function meta({ loaderData, params, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  const { destination } = loaderData;
  const place = placeOf(destination.slug);
  const { latitude, longitude, countryCode, region } = destination;
  return pageMeta({
    title: nameOf(destination, language),
    description: summaryOf(destination, language),
    image: place?.picture(place.photos.cover).src,
    data: {
      '@type': 'TouristDestination',
      name: nameOf(destination, language),
      description: summaryOf(destination, language),
      address: { '@type': 'PostalAddress', addressRegion: region, addressCountry: countryCode },
      ...(latitude != null && longitude != null && { geo: { '@type': 'GeoCoordinates', latitude, longitude } }),
    },
    pathname: location.pathname,
    site: matches[0].loaderData,
  });
}

export default function Destination({ loaderData: { destination, activities } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { revalidate } = useRevalidator();
  const place = placeOf(destination.slug);
  return (
    <>
      <Hero photo={place && <PlacePhoto picture={place.picture(place.photos.cover)} sizes={heroSizes(74)} className={heroPhoto} first />}>
        <h1 className="display text-[clamp(2.75rem,9vw,6.5rem)]">{nameOf(destination, language)}</h1>
        <p className="mt-5 max-w-xl text-lg">{summaryOf(destination, language)}</p>
        {destination.region && <p className="mt-3 text-sm">{t('destination.region')} <bdi className="font-medium">{destination.region}</bdi></p>}
      </Hero>
      <section className="page py-14 sm:py-24">
        <h2 className="display mb-8 text-3xl sm:text-5xl">{t('destination.activities')}</h2>
        {activities === null && <Notice onRetry={() => void revalidate()}>{t('error.unavailable')}</Notice>}
        {activities?.items.length === 0 && <Notice>{t('destination.noActivities')}</Notice>}
        {activities && place && <div className="my-10 max-w-4xl"><ActivityChart place={place} activities={activities.items} /></div>}
        {activities && activities.items.length > 0 && <ActivityGrid activities={activities.items} numbered={!!place} />}
        {activities && activities.totalPages > 1 && (
          <p className="mt-12"><Link className="button min-h-12" to={`/${language}/activities?destination=${destination.slug}`}>{t('activities.showAll')}</Link></p>
        )}
      </section>
      {place && (
        <section className="bg-deep">
          <ul className="grid sm:grid-cols-2">
            {place.photos.more.map((name) => (
              <li key={name}><PlacePhoto picture={place.picture(name)} sizes="(min-width: 40rem) 50vw, 100vw" className="aspect-3/2 h-full w-full object-cover" /></li>
            ))}
          </ul>
        </section>
      )}
    </>
  );
}

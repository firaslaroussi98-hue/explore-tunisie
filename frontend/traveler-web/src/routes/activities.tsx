import { useTranslation } from 'react-i18next';
import { Link, useNavigation, useSearchParams } from 'react-router';
import { ActivityChart } from '@/components/ActivityChart';
import { ActivityGrid } from '@/components/ActivityTile';
import { SearchFilters } from '@/components/SearchFilters';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { isFiltered, readFilters, today, toQuery } from '@/lib/searchFilters';
import { loadOrFail } from '@shared/api/client';
import type { ActivitySummary, Category, Destination, Page } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { Pager, pageNumber } from '@shared/components/Pager';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { placeOf } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/activities';

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const [categories, destinations] = await Promise.all([
    loadOrFail<Category[]>('/categories'), loadOrFail<Destination[]>('/destinations'),
  ]);
  const filters = readFilters(search, categories, destinations);
  const query = toQuery(filters, categories, destinations);
  query.set('page', String(pageNumber(search.get('page'))));
  query.set('size', '12');
  const activities = await loadOrFail<Page<ActivitySummary>>(`/activities?${query}`);
  return { filters, categories, destinations, activities, showsMap: search.has('map'), today: today() };
}

export function meta({ params, matches, location }: Route.MetaArgs) {
  const { t } = createI18n(isLanguage(params.lang) ? params.lang : defaultLanguage, '');
  return pageMeta({ title: t('activities.title'), description: t('activities.description'), pathname: location.pathname, search: location.search, site: matches[0].loaderData });
}

export default function Activities({ loaderData }: Route.ComponentProps) {
  const { filters, categories, destinations, activities, showsMap, today } = loaderData;
  const { t } = useTranslation();
  const language = useLanguage();
  const loading = useNavigation().state === 'loading';
  const [search] = useSearchParams();
  const otherView = new URLSearchParams(search);
  if (showsMap) otherView.delete('map'); else otherView.set('map', '1');
  const charts = destinations.flatMap(({ id, slug }) => {
    const place = placeOf(slug);
    return place && activities.items.some(({ destinationId }) => destinationId === id) ? [{ id, place }] : [];
  });
  return (
    <>
      <SearchFilters filters={filters} categories={categories} destinations={destinations} today={today} showsMap={showsMap} />
      <div className="page pb-20 pt-8 sm:pt-12" aria-busy={loading}>
        <div className="mb-8 flex flex-wrap items-end justify-between gap-4">
          <div>
            <h1 className="display text-3xl sm:text-5xl">{t('activities.title')}</h1>
            <p role="status" className="mt-3 text-muted">{t('activities.results', { total: activities.totalElements })}</p>
          </div>
          {charts.length > 0 && (
            <Link className="button-quiet" to={`?${otherView}`} preventScrollReset>{t(showsMap ? 'activities.hideMap' : 'activities.showMap')}</Link>
          )}
        </div>
        {showsMap && charts.map(({ id, place }) => (
          <div key={id} className="mb-12 max-w-4xl">
            {/* Numbers follow the list, also when it shows several places. */}
            <ActivityChart place={place} activities={activities.items} />
          </div>
        ))}
        {activities.items.length === 0 ? (
          <>
            <Notice>{t(filters.date ? 'activities.emptyDate' : 'activities.empty')}</Notice>
            {isFiltered(filters) && <Link className="button-quiet mt-6" to={`/${language}/activities`}>{t('activities.showAll')}</Link>}
          </>
        ) : <ActivityGrid activities={activities.items} numbered={showsMap} atTop={!showsMap} heading="h2" />}
        <Pager page={activities.page} totalPages={activities.totalPages} />
      </div>
    </>
  );
}

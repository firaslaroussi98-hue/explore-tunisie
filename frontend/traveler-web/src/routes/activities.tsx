import { useTranslation } from 'react-i18next';
import { Link, useLocation, useNavigation, useSearchParams } from 'react-router';
import { ActivityMap } from '@/components/ActivityMap';
import { ActivityGrid } from '@/components/ActivityTile';
import { NearMe } from '@/components/NearMe';
import { SearchFilters } from '@/components/SearchFilters';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { positionHeader, visitorPosition } from '@/lib/position';
import { isFiltered, readFilters, readNear, today, toQuery } from '@/lib/searchFilters';
import { loadOrFail } from '@shared/api/client';
import type { ActivitySummary, Category, Destination, Page, Region } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { Pager, pageNumber } from '@shared/components/Pager';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/activities';

const paged = (query: string, request: Request) => `/activities?${new URLSearchParams([
  ...new URLSearchParams(query), ['page', String(pageNumber(new URL(request.url).searchParams.get('page')))], ['size', '12'],
])}`;

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const [categories, regions, destinations] = await Promise.all([
    loadOrFail<Category[]>('/categories'), loadOrFail<Region[]>('/regions'), loadOrFail<Destination[]>('/destinations'),
  ]);
  const choices = { categories, regions, destinations };
  const filters = readFilters(search, choices);
  const query = toQuery(filters, choices).toString();
  return {
    filters, choices, query, near: readNear(search), position: null as string | null,
    activities: await loadOrFail<Page<ActivitySummary>>(paged(query, request)), showsMap: search.has('map'), today: today(),
  };
}

/** Only the browser knows where the visitor is, so it asks the service itself. Our web server never sees a position. */
export async function clientLoader({ request, serverLoader }: Route.ClientLoaderArgs) {
  const data = await serverLoader();
  const position = data.near ? visitorPosition() : null;
  if (!position) return data;
  const query = `${data.query}${data.query && '&'}withinKm=${data.near}`;
  return { ...data, query, position, activities: await loadOrFail<Page<ActivitySummary>>(paged(query, request), { headers: positionHeader(position) }) };
}

export function meta({ params, matches, location }: Route.MetaArgs) {
  const { t } = createI18n(isLanguage(params.lang) ? params.lang : defaultLanguage, '');
  return pageMeta({ title: t('activities.title'), description: t('activities.description'), pathname: location.pathname, search: location.search, site: matches[0].loaderData });
}

export default function Activities({ loaderData }: Route.ComponentProps) {
  const { filters, choices, query, near, position, activities, showsMap, today } = loaderData;
  const { t } = useTranslation();
  const language = useLanguage();
  const loading = useNavigation().state === 'loading';
  const byAssistant = (useLocation().state as { byAssistant?: boolean } | null)?.byAssistant;
  const [search] = useSearchParams();
  const otherView = new URLSearchParams(search);
  if (showsMap) otherView.delete('map'); else otherView.set('map', '1');
  return (
    <>
      <SearchFilters filters={filters} choices={choices} near={near} today={today} showsMap={showsMap} />
      <div className="page pb-20 pt-8 sm:pt-12" aria-busy={loading}>
        <div className="mb-8 flex flex-wrap items-end justify-between gap-4">
          <div>
            <h1 className="display text-3xl sm:text-5xl">{t('activities.title')}</h1>
            <p role="status" className="mt-3 text-muted">{t('activities.results', { total: activities.totalElements })}</p>
          </div>
          {(showsMap || activities.totalElements > 0) && (
            <Link className="button-quiet" to={`?${otherView}`} preventScrollReset>{t(showsMap ? 'activities.hideMap' : 'activities.showMap')}</Link>
          )}
        </div>
        {byAssistant && (
          <p className="mb-8 border-s-4 border-sun bg-surf p-4">
            {t('assistant.understood')} <Link className="text-sea underline underline-offset-4" to={`/${language}/activities`}>{t('activities.showAll')}</Link>
          </p>
        )}
        <NearMe near={near} active={!!position} />
        {showsMap && <ActivityMap key={`${query} ${position}`} query={query} position={position} />}
        {activities.items.length === 0 ? (
          <>
            <Notice>{t(filters.date ? 'activities.emptyDate' : position ? 'near.empty' : 'activities.empty')}</Notice>
            {isFiltered(filters) && <Link className="button-quiet mt-6" to={`/${language}/activities`}>{t('activities.showAll')}</Link>}
          </>
        ) : <ActivityGrid activities={activities.items} atTop={!showsMap} heading="h2" />}
        <Pager page={activities.page} totalPages={activities.totalPages} />
      </div>
    </>
  );
}

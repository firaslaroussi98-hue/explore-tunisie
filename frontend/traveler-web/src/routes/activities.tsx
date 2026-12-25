import { useTranslation } from 'react-i18next';
import { Form, Link } from 'react-router';
import { ActivityList } from '@/components/ActivityList';
import { Notice } from '@shared/components/Notice';
import { Pager, pageNumber } from '@shared/components/Pager';
import { createI18n } from '@/i18n';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { loadOrFail } from '@shared/api/client';
import type { ActivitySummary, Page } from '@shared/api/types';
import { pageMeta } from '@/lib/pageMeta';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/activities';

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const q = search.get('q')?.trim() ?? '';
  const category = search.get('category') ?? '';
  const query = new URLSearchParams({ page: String(pageNumber(search.get('page'))), size: '12' });
  if (q) query.set('q', q);
  if (category) query.set('categoryId', category);
  return { q, category, activities: await loadOrFail<Page<ActivitySummary>>(`/activities?${query}`) };
}

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return pageMeta({ title: createI18n(language, '').t('activities.title'), pathname: location.pathname, site: matches[0].loaderData });
}

export default function Activities({ loaderData: { q, category, activities } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <div className="page py-10">
      <h1 className="text-4xl">{t('activities.title')}</h1>
      <Form className="my-8 flex flex-wrap items-end gap-3" role="search">
        <label className="flex-1 basis-60">
          <span className="mb-1 block">{t('activities.search')}</span>
          <input key={q} type="search" name="q" defaultValue={q} maxLength={100}
                 className="min-h-11 w-full rounded-md border border-muted bg-white px-3" />
        </label>
        {category && <input type="hidden" name="category" value={category} />}
        <button className="button">{t('activities.submit')}</button>
      </Form>
      {activities.items.length === 0 ? (
        <>
          <Notice>{t('activities.empty')}</Notice>
          {(q || category) && <Link className="button-quiet mt-6" to={`/${language}/activities`}>{t('activities.showAll')}</Link>}
        </>
      ) : <ActivityList activities={activities.items} />}
      <Pager page={activities.page} totalPages={activities.totalPages} />
    </div>
  );
}

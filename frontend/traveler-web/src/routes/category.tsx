import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { ActivityGrid } from '@/components/ActivityTile';
import { Hero, overPhoto } from '@/components/Hero';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { loadOrFail } from '@shared/api/client';
import type { ActivitySummary, Category as CategoryData, Page } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { Pager, pageNumber } from '@shared/components/Pager';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { nameOf } from '@shared/names';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/category';

export const handle = overPhoto;

export async function loader({ params, request }: Route.LoaderArgs) {
  const categories = await loadOrFail<CategoryData[]>('/categories');
  const category = categories.find(({ code }) => code === params.code);
  if (!category) throw new Response(null, { status: 404 });
  const page = pageNumber(new URL(request.url).searchParams.get('page'));
  return { category, activities: await loadOrFail<Page<ActivitySummary>>(`/activities?categoryId=${category.id}&page=${page}&size=12`) };
}

export function meta({ loaderData, params, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  const name = nameOf(loaderData.category, language);
  return pageMeta({
    title: name, description: createI18n(language, '').t('category.description', { name }), pathname: location.pathname, search: location.search, site: matches[0].loaderData,
  });
}

export default function Category({ loaderData: { category, activities } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <>
      <Hero><h1 className="display text-[clamp(2.25rem,8vw,5.5rem)]">{nameOf(category, language)}</h1></Hero>
      <section className="page py-12 sm:py-16">
        <h2 className="sr-only">{t('activities.title')}</h2>
        {activities.items.length === 0 ? <Notice>{t('category.empty')}</Notice> : <ActivityGrid activities={activities.items} atTop />}
        <Pager page={activities.page} totalPages={activities.totalPages} />
        <p className="mt-12">
          <Link className="button-quiet" to={`/${language}/activities?category=${category.code}`}>{t('category.filter')}</Link>
        </p>
      </section>
    </>
  );
}

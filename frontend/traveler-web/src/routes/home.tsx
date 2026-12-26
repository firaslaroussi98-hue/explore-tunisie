import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { Coast } from '@/components/Coast';
import { Notice } from '@shared/components/Notice';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import type { Category, Destination } from '@shared/api/types';
import { pageMeta } from '@/lib/pageMeta';
import { useLanguage } from '@shared/useLanguage';
import { nameOf, summaryOf } from '@shared/names';
import type { Route } from './+types/home';

export async function loader() {
  const [destinations, categories] = await Promise.all([
    loadOrFail<Destination[]>('/destinations'), loadOrNull<Category[]>('/categories'),
  ]);
  return { destinations, categories };
}

export function meta({ matches, location }: Route.MetaArgs) {
  const site = matches[0].loaderData;
  return pageMeta({ title: site?.siteName ?? '', pathname: location.pathname, site });
}

export default function Home({ loaderData: { destinations, categories } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <>
      <section className="bg-deep pb-14 pt-10 text-white">
        <div className="page">
          <h1 className="max-w-2xl text-4xl sm:text-5xl">{t('home.title')}</h1>
          <p className="mt-5 max-w-xl text-lg text-white/85">{t('home.intro')}</p>
        </div>
      </section>
      <section className="page py-12">
        <h2 className="mb-6 text-2xl">{t('home.destinations')}</h2>
        {destinations.length === 0 && <Notice>{t('home.noDestinations')}</Notice>}
        <ul className="grid gap-8 md:grid-cols-2">
          {destinations.map((destination) => (
            <li key={destination.id} className="relative overflow-hidden rounded-lg bg-white">
              <Coast className="h-52 w-full" />
              <div className="p-5">
                <h3 className="text-2xl">
                  <Link className="after:absolute after:inset-0 hover:text-sea" to={`/${language}/destinations/${destination.slug}`}>
                    {nameOf(destination, language)}
                  </Link>
                </h3>
                <p className="mt-2 text-muted">{summaryOf(destination, language)}</p>
              </div>
            </li>
          ))}
        </ul>
      </section>
      {categories && categories.length > 0 && (
        <section className="page">
          <h2 className="mb-5 text-2xl">{t('home.categories')}</h2>
          <ul className="flex flex-wrap gap-x-3 gap-y-3">
            {categories.map((category) => (
              <li key={category.id}>
                <Link className="button-quiet" to={`/${language}/activities?category=${category.id}`}>{nameOf(category, language)}</Link>
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  );
}

import { useTranslation } from 'react-i18next';
import { Form, Link, useRevalidator } from 'react-router';
import { ActivityGrid, ActivityTile } from '@/components/ActivityTile';
import { Hero, heroPhoto, heroSizes, overPhoto } from '@/components/Hero';
import { PlacePhoto } from '@/components/PlacePhoto';
import { createI18n } from '@/i18n';
import { absolute, pageMeta } from '@/lib/pageMeta';
import { today } from '@/lib/searchFilters';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import type { ActivitySummary, Category, Destination, Page } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { nameOf, summaryOf } from '@shared/names';
import { placeOf } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/home';

export const handle = overPhoto;

export async function loader() {
  const [destinations, categories, activities] = await Promise.all([
    loadOrFail<Destination[]>('/destinations'), loadOrNull<Category[]>('/categories'),
    loadOrNull<Page<ActivitySummary>>('/activities?size=4'),
  ]);
  return { destinations, categories, activities, today: today() };
}

export function meta({ loaderData, params, matches, location }: Route.MetaArgs) {
  const site = matches[0].loaderData;
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  const place = firstPlace(loaderData?.destinations);
  return pageMeta({
    title: site?.siteName ?? '',
    description: createI18n(language, '').t('home.description'),
    image: place?.picture(place.photos.home).src,
    data: {
      '@type': 'WebSite',
      name: site?.siteName,
      url: absolute(location.pathname, site),
      inLanguage: language,
      potentialAction: {
        '@type': 'SearchAction',
        target: `${absolute(location.pathname, site)}/activities?q={search_term_string}`,
        'query-input': 'required name=search_term_string',
      },
    },
    pathname: location.pathname,
    site,
  });
}

/** A destination that was just added has no photos yet, and may come first. */
const firstPlace = (destinations: Destination[] = []) => destinations.map(({ slug }) => placeOf(slug)).find(Boolean);

/** Four photos of different sizes, so that the page does not look like a catalogue. */
const layout = [
  { span: 'sm:col-span-7', shape: 'aspect-4/5 sm:aspect-square', sizes: '(min-width: 80rem) 44rem, (min-width: 40rem) 58vw, 75vw' },
  { span: 'sm:col-span-5 sm:self-end', shape: 'aspect-4/3 sm:aspect-4/5', sizes: '(min-width: 80rem) 31rem, (min-width: 40rem) 42vw, 75vw' },
  { span: 'sm:col-span-5', shape: 'aspect-4/3 sm:aspect-4/5', sizes: '(min-width: 80rem) 31rem, (min-width: 40rem) 42vw, 75vw' },
  { span: 'sm:col-span-7 sm:self-end', shape: 'aspect-4/5 sm:aspect-4/3', sizes: '(min-width: 80rem) 44rem, (min-width: 40rem) 58vw, 75vw' },
];

export default function Home({ loaderData: { destinations, categories, activities, today } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { revalidate } = useRevalidator();
  const first = firstPlace(destinations);
  const items = activities?.items ?? [];
  return (
    <>
      <Hero tall photo={first && <PlacePhoto picture={first.picture(first.photos.home)} sizes={heroSizes(92)} className={heroPhoto} first decorative />}>
        <h1 className="display max-w-4xl text-[clamp(2.75rem,9vw,6.5rem)]">{t('home.title')}</h1>
        <p className="mt-4 max-w-md text-lg">{t('home.intro')}</p>
        <Form action={`/${language}/activities`} role="search" className="mt-7 flex max-w-2xl flex-wrap rounded-sm bg-white text-ink">
          <label className="min-w-0 flex-1 basis-48 px-4 py-2">
            <span className="block text-xs text-muted">{t('activities.search')}</span>
            <input type="search" name="q" maxLength={100} className="min-h-7 w-full" />
          </label>
          <label className="hidden w-44 border-s border-line px-4 py-2 sm:block">
            <span className="block text-xs text-muted">{t('activities.filter.date')}</span>
            <input type="date" name="date" min={today} className="min-h-7 w-full" />
          </label>
          <button className="min-h-14 cursor-pointer rounded-e-sm bg-sun px-6 font-medium text-deep hover:bg-white">{t('activities.submit')}</button>
        </Form>
      </Hero>

      <section className="page py-14 sm:py-24">
        <h2 className="display mb-8 text-3xl sm:text-5xl">{t('home.activities')}</h2>
        {activities === null && <Notice onRetry={() => void revalidate()}>{t('error.unavailable')}</Notice>}
        {activities && items.length === 0 && <Notice>{t('home.noActivities')}</Notice>}
        {items.length > 0 && items.length < layout.length && <ActivityGrid activities={items} />}
        {items.length >= layout.length && (
          <ul className="-mx-5 grid gap-10 sm:mx-0 sm:grid-cols-12 sm:gap-x-8 sm:gap-y-16">
            {layout.map(({ span, shape, sizes }, index) => (
              <li key={items[index]!.id} className={span}><ActivityTile activity={items[index]!} shape={shape} sizes={sizes} /></li>
            ))}
          </ul>
        )}
        {items.length > 0 && <p className="mt-12"><Link className="button min-h-12" to={`/${language}/activities`}>{t('activities.showAll')}</Link></p>}
      </section>

      {destinations.length === 0 && <section className="page pb-14"><Notice>{t('home.noDestinations')}</Notice></section>}
      {destinations.map((destination) => {
        const place = placeOf(destination.slug);
        return (
          <section key={destination.id} className="on-dark bg-sea text-white">
            {place && <PlacePhoto picture={place.picture(place.photos.wide)} sizes="100vw" className="h-[70svh] max-h-[44rem] w-full object-cover" />}
            <div className="page grid gap-6 py-14 sm:grid-cols-2 sm:py-20">
              <h2 className="display text-3xl sm:text-5xl">{nameOf(destination, language)}</h2>
              <div className="max-w-md sm:justify-self-end">
                <p className="text-lg">{summaryOf(destination, language)}</p>
                <Link className="mt-5 inline-flex min-h-11 items-center underline underline-offset-4 hover:no-underline" to={`/${language}/destinations/${destination.slug}`}>
                  {t('home.discover', { name: nameOf(destination, language) })}
                </Link>
              </div>
            </div>
          </section>
        );
      })}

      {categories && categories.length > 0 && (
        <section className="on-dark bg-deep text-white">
          <div className="page py-14 sm:py-24">
            <h2 className="mb-4 text-lg text-white/80">{t('home.categories')}</h2>
            <ul>
              {categories.map((category) => (
                <li key={category.id}>
                  <Link className="display block border-t border-white/20 py-4 text-3xl hover:text-sun sm:text-6xl" to={`/${language}/categories/${category.code}`}>
                    {nameOf(category, language)}
                  </Link>
                </li>
              ))}
            </ul>
          </div>
        </section>
      )}
    </>
  );
}

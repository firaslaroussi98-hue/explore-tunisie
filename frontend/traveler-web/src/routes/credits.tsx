import { useTranslation } from 'react-i18next';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { loadOrNull } from '@shared/api/client';
import type { Destination } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { places } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/credits';

export async function loader() {
  return { destinations: await loadOrNull<Destination[]>('/destinations') };
}

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return pageMeta({ title: createI18n(language, '').t('credits.title'), pathname: location.pathname, site: matches[0].loaderData });
}

/** The licences of the photos and of the coastline ask for this page. */
export default function Credits({ loaderData: { destinations } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const link = 'text-sea underline underline-offset-4';
  return (
    <div className="page py-12">
      <h1 className="display text-4xl sm:text-5xl">{t('credits.title')}</h1>
      <p className="mt-5 max-w-2xl">{t('credits.changes')}</p>
      {destinations === null && <div className="mt-6"><Notice>{t('error.unavailable')}</Notice></div>}
      <ul className="mt-10 grid gap-8 sm:grid-cols-2">
        {destinations?.flatMap(({ photos }) => photos).map((photo) => (
          <li key={photo.id} className="flex gap-4">
            <img src={photo.small} alt={{ fr: photo.altFr, ar: photo.altAr, en: photo.altEn }[language]} loading="lazy" className="size-32 shrink-0 rounded-sm object-cover" />
            <div className="min-w-0">
              <p><bdi>{photo.author}</bdi></p>
              <p>{photo.licenceUrl ? <a className={link} href={photo.licenceUrl}><bdi>{photo.licence}</bdi></a> : <bdi>{photo.licence}</bdi>}</p>
              {photo.sourceUrl && <p><a className={link} href={photo.sourceUrl}>{t('credits.source')}</a></p>}
            </div>
          </li>
        ))}
        {places.flatMap((place) => Object.keys(place.credits).map((name) => place.picture(name))).map((picture) => (
          <li key={picture.source} className="flex gap-4">
            <img src={picture.src} srcSet={picture.srcSet} sizes="8rem" alt={picture.alt[language]} loading="lazy" className="size-32 shrink-0 rounded-sm object-cover" />
            <div className="min-w-0">
              <p><a className={link} href={picture.source}><bdi>{picture.title}</bdi></a></p>
              <p><bdi>{picture.author}</bdi></p>
              <p><a className={link} href={picture.licenceUrl}><bdi>{picture.licence}</bdi></a></p>
            </div>
          </li>
        ))}
      </ul>
      <h2 className="mt-12 text-2xl">{t('chart.title')}</h2>
      <p className="mt-3">{t('credits.map')} <a className={link} href="https://www.openstreetmap.org/copyright"><bdi>© OpenStreetMap contributors, ODbL</bdi></a>. {t('credits.mapSource')}</p>
      <p className="mt-3">{t('credits.coast')} <a className={link} href="https://www.openstreetmap.org/copyright"><bdi>© OpenStreetMap contributors, ODbL</bdi></a></p>
    </div>
  );
}

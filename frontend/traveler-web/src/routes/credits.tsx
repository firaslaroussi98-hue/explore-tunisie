import { useTranslation } from 'react-i18next';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { places } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/credits';

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return pageMeta({ title: createI18n(language, '').t('credits.title'), pathname: location.pathname, site: matches[0].loaderData });
}

/** The licences of the photos and of the coastline ask for this page. */
export default function Credits() {
  const { t } = useTranslation();
  const language = useLanguage();
  const link = 'text-sea underline underline-offset-4';
  return (
    <div className="page py-12">
      <h1 className="display text-4xl sm:text-5xl">{t('credits.title')}</h1>
      <p className="mt-5 max-w-2xl">{t('credits.changes')}</p>
      <ul className="mt-10 grid gap-8 sm:grid-cols-2">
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
      <p className="mt-3">{t('credits.coast')} <a className={link} href="https://www.openstreetmap.org/copyright"><bdi>© OpenStreetMap contributors, ODbL</bdi></a></p>
    </div>
  );
}

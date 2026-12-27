import { pageNumber } from '@shared/components/Pager';
import { isLanguage, languages, translatedPath } from '@shared/languages';

type Site = { siteName: string; publicUrl: string } | undefined;

interface PageMeta {
  title: string;
  description?: string;
  /** Shown when somebody shares the page. */
  image?: string;
  /** What the page is about, for search engines (schema.org). */
  data?: Record<string, unknown>;
  pathname: string;
  /** Of a page with a list. Only the page number matters to search engines, not the filters. */
  search?: string;
  site: Site;
}

/** Full address: the API and the build give addresses without the name of the site. */
export const absolute = (address: string, site: Site) => new URL(address, site?.publicUrl ?? 'http://localhost').href;

/** Title, description, canonical address and the same page in the other languages. */
export function pageMeta({ title, description, image, data, pathname, search, site }: PageMeta) {
  const language = pathname.split('/')[1];
  const number = pageNumber(new URLSearchParams(search).get('page'));
  const page = number > 0 ? `?page=${number}` : '';
  return [
    { title: site && title !== site.siteName ? `${title} · ${site.siteName}` : title },
    ...(description ? [{ name: 'description', content: description }, { property: 'og:description', content: description }] : []),
    { property: 'og:title', content: title },
    { property: 'og:type', content: 'website' },
    { property: 'og:url', content: absolute(pathname + page, site) },
    ...(image ? [{ property: 'og:image', content: absolute(image, site) }, { name: 'twitter:card', content: 'summary_large_image' }] : []),
    ...(isLanguage(language) ? [{ property: 'og:locale', content: language }] : []),
    { tagName: 'link', rel: 'canonical', href: absolute(pathname + page, site) },
    ...languages.map((other) => ({
      tagName: 'link', rel: 'alternate', hrefLang: other, href: absolute(translatedPath(pathname, other) + page, site),
    })),
    ...(data ? [{ 'script:ld+json': { '@context': 'https://schema.org', ...data } }] : []),
  ];
}

/** For search engines, and only when somebody reviewed it. */
export function stars(rating: { average: number; count: number } | undefined) {
  return rating && rating.count > 0
    ? { aggregateRating: { '@type': 'AggregateRating', ratingValue: rating.average, reviewCount: rating.count, bestRating: 5, worstRating: 1 } } : {};
}

/** A provider writes long texts; a search engine shows about this much. */
export function shorten(text: string | undefined, length = 160): string | undefined {
  const line = text?.replace(/\s+/g, ' ').trim();
  if (!line || line.length <= length) return line || undefined;
  return `${line.slice(0, length).replace(/\s+\S*$/, '')}…`;
}

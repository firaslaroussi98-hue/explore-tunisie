import { isLanguage, languages, translatedPath } from '@shared/languages';

interface PageMeta {
  title: string;
  description?: string;
  pathname: string;
  site: { siteName: string; publicUrl: string } | undefined;
}

/** Title, description, canonical address and the same page in the other languages. */
export function pageMeta({ title, description, pathname, site }: PageMeta) {
  const url = (path: string) => `${site?.publicUrl ?? ''}${path}`;
  const language = pathname.split('/')[1];
  return [
    { title: site && title !== site.siteName ? `${title} · ${site.siteName}` : title },
    ...(description ? [{ name: 'description', content: description }, { property: 'og:description', content: description }] : []),
    { property: 'og:title', content: title },
    ...(isLanguage(language) ? [{ property: 'og:locale', content: language }] : []),
    { tagName: 'link', rel: 'canonical', href: url(pathname) },
    ...languages.map((other) => ({
      tagName: 'link', rel: 'alternate', hrefLang: other, href: url(translatedPath(pathname, other)),
    })),
  ];
}

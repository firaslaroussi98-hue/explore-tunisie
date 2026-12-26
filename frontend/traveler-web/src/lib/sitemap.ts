import { languages } from '@shared/languages';

const escape = (text: string) => text.replace(/[&<>"']/g, (character) => `&#${character.charCodeAt(0)};`);

/** Each path in every language, and each time with the addresses of the other ones. */
export function sitemap(site: string, paths: string[]): string {
  const address = (language: string, path: string) => escape(new URL(`/${language}${path}`, site).href);
  const entries = paths.flatMap((path) => {
    const others = languages.map((other) => `<xhtml:link rel="alternate" hreflang="${other}" href="${address(other, path)}"/>`).join('');
    return languages.map((language) => `<url><loc>${address(language, path)}</loc>${others}</url>`);
  });
  return `<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">
${entries.join('\n')}
</urlset>
`;
}

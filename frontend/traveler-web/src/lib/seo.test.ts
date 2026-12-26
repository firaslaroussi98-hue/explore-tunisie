import { expect, it } from 'vitest';
import { pageMeta, shorten } from './pageMeta';
import { sitemap } from './sitemap';

const site = { siteName: 'Explore Tunisia', publicUrl: 'https://example.tn' };

it('lists every page in every language with its translations', () => {
  const xml = new DOMParser().parseFromString(sitemap(site.publicUrl, ['', '/activities/a&b']), 'application/xml');
  expect(xml.querySelector('parsererror')).toBeNull();
  const pages = [...xml.querySelectorAll('url')];
  expect(pages).toHaveLength(6);
  expect(pages[4]?.querySelector('loc')?.textContent).toBe('https://example.tn/ar/activities/a&b');
  expect(pages[4]?.getElementsByTagName('xhtml:link')).toHaveLength(3);
});

it('gives full addresses to search engines', () => {
  const meta = pageMeta({ title: 'Kayak', image: '/images/x.webp', data: { '@type': 'TouristTrip' }, pathname: '/fr/activities/1', site });
  expect(meta).toContainEqual({ title: 'Kayak · Explore Tunisia' });
  expect(meta).toContainEqual({ property: 'og:image', content: 'https://example.tn/images/x.webp' });
  expect(meta).toContainEqual({ tagName: 'link', rel: 'canonical', href: 'https://example.tn/fr/activities/1' });
  expect(meta).toContainEqual({ 'script:ld+json': { '@context': 'https://schema.org', '@type': 'TouristTrip' } });
});

it('shortens at a word', () => {
  expect(shorten('  one\n two ')).toBe('one two');
  expect(shorten('un deux trois', 9)).toBe('un deux…');
  expect(shorten('')).toBeUndefined();
});

import { expect, it } from 'vitest';
import { pageMeta, shorten, stars } from './pageMeta';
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

it('keeps the page number in the address for search engines, and drops the filters', () => {
  const address = (search: string) => pageMeta({ title: 'Kayak', pathname: '/fr/activities', search, site })
    .flatMap((tag) => ('href' in tag ? [tag.href] : []));
  expect(address('?q=mer&page=2')).toEqual(['fr', 'fr', 'ar', 'en'].map((language) => `https://example.tn/${language}/activities?page=2`));
  expect(address('?q=mer&page=0')[0]).toBe('https://example.tn/fr/activities');
});

it('gives search engines a rating only when there are reviews', () => {
  expect(stars(undefined)).toEqual({});
  expect(stars({ average: 0, count: 0 })).toEqual({});
  expect(stars({ average: 4.33, count: 3 }).aggregateRating).toMatchObject({ ratingValue: 4.33, reviewCount: 3 });
});

it('shortens at a word', () => {
  expect(shorten('  one\n two ')).toBe('one two');
  expect(shorten('un deux trois', 9)).toBe('un deux…');
  expect(shorten('')).toBeUndefined();
});

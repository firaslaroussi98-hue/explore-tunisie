import { sitemap } from '@/lib/sitemap';
import { loadOrFail } from '@shared/api/client';
import type { ActivitySummary, Category, Destination, Page, Region } from '@shared/api/types';

/** A sitemap may hold 50,000 addresses, and each page has one per language. */
const maxActivities = 10_000;

/** Every public page. When a service is down the answer is 503, never a shorter list. */
export async function loader() {
  const [categories, regions, destinations] = await Promise.all([
    loadOrFail<Category[]>('/categories'), loadOrFail<Region[]>('/regions'), loadOrFail<Destination[]>('/destinations'),
  ]);
  const activities: ActivitySummary[] = [];
  for (let page = 0, pages = 1; page < pages && activities.length < maxActivities; page++) {
    const found = await loadOrFail<Page<ActivitySummary>>(`/activities?page=${page}&size=100`);
    activities.push(...found.items);
    pages = found.totalPages;
  }
  const paths = [
    '', '/activities', '/contact', '/terms', '/privacy',
    ...regions.map(({ slug }) => `/regions/${slug}`),
    ...destinations.map(({ slug }) => `/destinations/${slug}`),
    ...categories.map(({ code }) => `/categories/${code}`),
    ...activities.map(({ id }) => `/activities/${id}`),
    ...new Set(activities.map(({ providerId }) => `/providers/${providerId}`)),
  ];
  return new Response(sitemap(process.env.PUBLIC_URL ?? 'http://localhost:8080', paths), {
    headers: { 'Content-Type': 'application/xml; charset=utf-8', 'Cache-Control': 'public, max-age=3600' },
  });
}

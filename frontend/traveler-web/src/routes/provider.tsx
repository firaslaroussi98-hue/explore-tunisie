import { useTranslation } from 'react-i18next';
import { Link, useRevalidator } from 'react-router';
import { ActivityGrid } from '@/components/ActivityTile';
import { Hero, overPhoto } from '@/components/Hero';
import { RatingLine, ReviewList } from '@/components/Reviews';
import { absolute, pageMeta, shorten, stars } from '@/lib/pageMeta';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import type { ActivitySummary, Page, PublicProvider, PublicReview, ReviewSummary } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { Pager, pageNumber } from '@shared/components/Pager';
import { formatDate } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/provider';

export const handle = overPhoto;

export async function loader({ params, request }: Route.LoaderArgs) {
  const provider = await loadOrFail<PublicProvider>(`/providers/${encodeURIComponent(params.id)}`);
  const page = pageNumber(new URL(request.url).searchParams.get('page'));
  const [activities, reviews, summary] = await Promise.all([
    loadOrNull<Page<ActivitySummary>>(`/activities?providerId=${provider.id}&page=${page}&size=12`),
    loadOrNull<Page<PublicReview>>(`/providers/${provider.id}/reviews?size=5`), loadOrNull<ReviewSummary>(`/providers/${provider.id}/reviews/summary`),
  ]);
  return { provider, activities, reviews, rating: summary ? { average: summary.averageRating, count: summary.totalReviews } : undefined };
}

export function meta({ loaderData, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const { businessName, description } = loaderData.provider;
  const site = matches[0].loaderData;
  return pageMeta({
    title: businessName,
    description: shorten(description),
    data: { '@type': 'Organization', name: businessName, description: shorten(description, 500), url: absolute(location.pathname, site), ...stars(loaderData.rating) },
    pathname: location.pathname,
    search: location.search,
    site,
  });
}

export default function Provider({ loaderData: { provider, activities, reviews, rating } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { revalidate } = useRevalidator();
  return (
    <>
      <Hero>
        <h1 className="display text-[clamp(2.25rem,7vw,5rem)]"><bdi>{provider.businessName}</bdi></h1>
        <p className="mt-4">{t('provider.since', { date: formatDate(provider.memberSince, language) })} · {t('activity.verified')}</p>
        <RatingLine rating={rating} className="mt-2 text-lg" />
      </Hero>
      <div className="page py-12 sm:py-16">
        {provider.description
          ? <><p className="text-sm text-muted">{t('common.original')}</p><p className="max-w-2xl whitespace-pre-line text-lg" dir="auto">{provider.description}</p></>
          : <p className="text-muted">{t('provider.noText')}</p>}
        <h2 className="display mb-8 mt-14 text-3xl sm:text-5xl">{t('activities.title')}</h2>
        {activities === null && <Notice onRetry={() => void revalidate()}>{t('error.unavailable')}</Notice>}
        {activities?.items.length === 0 && <Notice>{t('provider.noActivities')}</Notice>}
        {activities && activities.items.length > 0 && <ActivityGrid activities={activities.items} atTop />}
        {activities && <Pager page={activities.page} totalPages={activities.totalPages} />}
        <h2 className="display mb-6 mt-14 text-3xl sm:text-5xl">{t('activity.reviews')}</h2>
        {reviews === null && <Notice onRetry={() => void revalidate()}>{t('error.unavailable')}</Notice>}
        {reviews?.items.length === 0 && <Notice>{t('activity.noReviews')}</Notice>}
        {reviews && reviews.items.length > 0 && <ReviewList reviews={reviews.items} titles />}
        {reviews && reviews.totalPages > 1 && <Link className="button-quiet mt-6" to={`/${language}/providers/${provider.id}/reviews`}>{t('review.all')}</Link>}
      </div>
    </>
  );
}

import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { RatingLine, ReviewList } from '@/components/Reviews';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { textFor } from '@shared/activity';
import { loadOrFail } from '@shared/api/client';
import type { ActivityDetail, Page, PublicProvider, PublicReview, ReviewSummary } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { Pager, pageNumber } from '@shared/components/Pager';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/reviews';

/** All reviews of an activity or of a provider. Asking for these first makes a hidden one a 404. */
export async function loader({ params, request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  const kind = url.pathname.split('/')[2] === 'providers' ? 'providers' : 'activities';
  const path = `/${kind}/${encodeURIComponent(params.id)}`;
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  const name = kind === 'providers'
    ? loadOrFail<PublicProvider>(path).then(({ businessName }) => businessName)
    : loadOrFail<ActivityDetail>(path).then(({ texts, originalLanguage, title }) => textFor(texts, originalLanguage, language).text?.title ?? title);
  const [of, reviews, summary] = await Promise.all([
    name, loadOrFail<Page<PublicReview>>(`${path}/reviews?page=${pageNumber(url.searchParams.get('page'))}&size=20`),
    loadOrFail<ReviewSummary>(`${path}/reviews/summary`),
  ]);
  return { kind, path, name: of, reviews, rating: { average: summary.averageRating, count: summary.totalReviews } } as const;
}

export function meta({ loaderData, params, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const { t } = createI18n(isLanguage(params.lang) ? params.lang : defaultLanguage, '');
  return pageMeta({ title: `${t('activity.reviews')} · ${loaderData.name}`, pathname: location.pathname, search: location.search, site: matches[0].loaderData });
}

export default function Reviews({ loaderData: { kind, path, name, reviews, rating } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <div className="page py-10">
      <h1 className="text-4xl">{t('activity.reviews')}</h1>
      <p className="mt-3"><Link className="inline-flex min-h-11 items-center text-lg text-sea underline underline-offset-4" to={`/${language}${path}`}><bdi>{name}</bdi></Link></p>
      <RatingLine rating={rating} className="mb-6 text-lg" />
      {reviews.items.length === 0 ? <Notice>{t('activity.noReviews')}</Notice> : <ReviewList reviews={reviews.items} titles={kind === 'providers'} />}
      <Pager page={reviews.page} totalPages={reviews.totalPages} />
    </div>
  );
}

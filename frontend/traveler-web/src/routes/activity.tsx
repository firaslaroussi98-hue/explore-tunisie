import { useTranslation } from 'react-i18next';
import { Link, useRevalidator } from 'react-router';
import { Notice } from '@shared/components/Notice';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import type { ActivityDetail, Page, PublicReview, Schedule } from '@shared/api/types';
import { formatDate, formatDateTime, formatDuration, formatMoney } from '@shared/format';
import { pageMeta } from '@/lib/pageMeta';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/activity';

export async function loader({ params }: Route.LoaderArgs) {
  const path = `/activities/${encodeURIComponent(params.id)}`;
  const activity = await loadOrFail<ActivityDetail>(path);
  const [schedules, reviews] = await Promise.all([
    loadOrNull<Schedule[]>(`${path}/schedules`), loadOrNull<Page<PublicReview>>(`${path}/reviews?size=5`),
  ]);
  return { activity, schedules, reviews };
}

export function meta({ loaderData, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const { title, summary } = loaderData.activity;
  return pageMeta({ title, description: summary, pathname: location.pathname, site: matches[0].loaderData });
}

export default function Activity({ loaderData: { activity, schedules, reviews } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { revalidate } = useRevalidator();
  const retry = () => void revalidate();
  const facts = [
    [t('activity.duration'), formatDuration(activity.durationMinutes, language)],
    [t('activity.group'), t('activity.people', { min: activity.minParticipants, max: activity.maxParticipants })],
    [t('activity.languages'), activity.languages?.join(', ')],
  ];
  // Written by the provider in one language until milestone 3 adds translations.
  const texts = [
    [t('activity.meetingPoint'), activity.meetingPoint],
    [t('activity.included'), activity.includedItems],
    [t('activity.excluded'), activity.excludedItems],
    [t('activity.requirements'), activity.requirements],
  ];
  return (
    <div className="page grid gap-12 py-10 md:grid-cols-[1fr_20rem]">
      <article>
        <h1 className="text-4xl" dir="auto">{activity.title}</h1>
        {activity.providerName && (
          <p className="mt-3">{t('activity.by')} <Link className="text-sea underline" to={`/${language}/providers/${activity.providerId}`}><bdi>{activity.providerName}</bdi></Link></p>
        )}
        <dl className="my-8 flex flex-wrap gap-x-10 gap-y-4 border-y border-line py-5">
          {facts.map(([label, value]) => value && <div key={label}><dt className="text-sm text-muted">{label}</dt><dd>{value}</dd></div>)}
        </dl>
        {activity.description && (
          <>
            <p className="text-sm text-muted">{t('common.original')}</p>
            <p className="whitespace-pre-line" dir="auto">{activity.description}</p>
          </>
        )}
        {texts.map(([label, value]) => value && (
          <section key={label} className="mt-8"><h2 className="text-xl">{label}</h2><p className="mt-2 whitespace-pre-line" dir="auto">{value}</p></section>
        ))}
        <section className="mt-12">
          <h2 className="mb-4 text-2xl">{t('activity.reviews')}</h2>
          {reviews === null && <Notice onRetry={retry}>{t('error.unavailable')}</Notice>}
          {reviews?.items.length === 0 && <Notice>{t('activity.noReviews')}</Notice>}
          <ul className="space-y-6">
            {reviews?.items.map((review) => (
              <li key={review.id}>
                <p className="font-medium">{t('activity.rating', { rating: review.rating })}</p>
                <p dir="auto">{review.comment}</p>
                <p className="text-sm text-muted">{formatDate(review.createdAt, language)}</p>
              </li>
            ))}
          </ul>
        </section>
      </article>
      <aside>
        <p className="text-muted">{t('activity.from')}</p>
        <p><strong className="text-3xl font-medium">{formatMoney(activity.priceAmount, activity.priceCurrency, language)}</strong> <span>{t('activity.perPerson')}</span></p>
        <h2 className="mb-3 mt-8 text-xl">{t('activity.dates')}</h2>
        {schedules === null && <Notice onRetry={retry}>{t('error.unavailable')}</Notice>}
        {schedules?.length === 0 && <Notice>{t('activity.noDates')}</Notice>}
        <ul className="divide-y divide-line">
          {schedules?.map((schedule) => (
            <li key={schedule.id} className="py-3">
              {formatDateTime(schedule.startAt, language)}
              <span className="block text-sm text-muted">{t('activity.places', { places: schedule.remainingCapacity })}</span>
            </li>
          ))}
        </ul>
        <p className="mt-6 border-s-4 border-sun ps-4">{t('activity.bookingSoon')}</p>
      </aside>
    </div>
  );
}

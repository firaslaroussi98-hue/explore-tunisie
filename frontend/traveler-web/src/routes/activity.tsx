import { useTranslation } from 'react-i18next';
import { Link, useRevalidator } from 'react-router';
import { pageLanguage, spokenLanguage, textFor } from '@shared/activity';
import { Notice } from '@shared/components/Notice';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import type { ActivityDetail, Page, PublicReview, Schedule } from '@shared/api/types';
import { formatDate, formatDateTime, formatDuration, formatMoney } from '@shared/format';
import { directionOf, isLanguage, languageNames } from '@shared/languages';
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

export function meta({ loaderData, params, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const { activity } = loaderData;
  const language = isLanguage(params.lang) ? params.lang : pageLanguage(activity.originalLanguage);
  const { text } = textFor(activity.texts, activity.originalLanguage, language);
  return pageMeta({ title: text?.title ?? activity.title, description: text?.summary, pathname: location.pathname, site: matches[0].loaderData });
}

export default function Activity({ loaderData: { activity, schedules, reviews } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { revalidate } = useRevalidator();
  const retry = () => void revalidate();
  const facts = [
    [t('activity.duration'), formatDuration(activity.durationMinutes, language)],
    [t('activity.group'), t('activity.people', { min: activity.minParticipants, max: activity.maxParticipants })],
    [t('activity.languages'), activity.languages?.map((code) => spokenLanguage(code, language)).join(', ')],
    [t('activity.cancellation'), activity.cancellationPolicy && t(`activity.policy.${activity.cancellationPolicy}`)],
  ];
  const { text, language: written, isOriginal } = textFor(activity.texts, activity.originalLanguage, language);
  const inWritten = { lang: written, dir: directionOf(written) };
  const title = text?.title ?? activity.title;
  const texts = [
    [t('activity.meetingPoint'), text?.meetingPoint],
    [t('activity.included'), text?.included],
    [t('activity.excluded'), text?.excluded],
    [t('activity.requirements'), text?.requirements],
  ];
  return (
    <div className="page grid gap-12 py-10 md:grid-cols-[1fr_20rem]">
      <article>
        <h1 className="text-4xl" {...inWritten}>{title}</h1>
        {activity.providerName && (
          <p className="mt-3">{t('activity.by')} <Link className="text-sea underline" to={`/${language}/providers/${activity.providerId}`}><bdi>{activity.providerName}</bdi></Link></p>
        )}
        <dl className="my-8 flex flex-wrap gap-x-10 gap-y-4 border-y border-line py-5">
          {facts.map(([label, value]) => value && <div key={label}><dt className="text-sm text-muted">{label}</dt><dd>{value}</dd></div>)}
        </dl>
        {activity.photos.length > 0 && (
          <ul className="mb-8 grid grid-cols-2 gap-3">
            {activity.photos.map((photo, index) => (
              <li key={photo.id} className="first:col-span-2">
                <a href={photo.large}>
                  <img src={index === 0 ? photo.medium : photo.small} srcSet={`${photo.small} 480w, ${photo.medium} 960w, ${photo.large} 1600w`}
                       sizes={index === 0 ? '(min-width: 48rem) 40rem, 100vw' : '(min-width: 48rem) 20rem, 50vw'}
                       loading={index === 0 ? 'eager' : 'lazy'} alt={t('activity.photo', { number: index + 1, title })}
                       className="aspect-4/3 w-full rounded-md object-cover" />
                </a>
              </li>
            ))}
          </ul>
        )}
        {isOriginal && <p className="mb-2 text-sm text-muted">{t('common.original')} · <span lang={written}>{languageNames[written]}</span></p>}
        <p className="whitespace-pre-line" {...inWritten}>{text?.description}</p>
        {texts.map(([label, value]) => value && (
          <section key={label} className="mt-8"><h2 className="text-xl">{label}</h2><p className="mt-2 whitespace-pre-line" {...inWritten}>{value}</p></section>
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

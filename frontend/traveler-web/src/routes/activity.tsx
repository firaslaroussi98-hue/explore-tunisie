import { useTranslation } from 'react-i18next';
import { Link, useRevalidator } from 'react-router';
import { Euros } from '@/components/Euros';
import { ActivityDates } from '@/components/ActivityDates';
import { Directions } from '@/components/Directions';
import { TripProgramme } from '@/components/TripProgramme';
import { Hero, heroPhoto, heroSizes, overPhoto } from '@/components/Hero';
import { RatingLine, ReviewList } from '@/components/Reviews';
import { absolute, pageMeta, shorten, stars } from '@/lib/pageMeta';
import { pageLanguage, photoWidths, spokenLanguage, textFor } from '@shared/activity';
import { loadOrFail, loadOrNull } from '@shared/api/client';
import { cancellationText, type CancellationRules } from '@shared/cancellation';
import type { ActivityDetail, Destination, Page, PublicReview, Schedule } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { SeaChart } from '@shared/components/SeaChart';
import { formatLength, formatMoney, formatPeriod, toDinars } from '@shared/format';
import { directionOf, isLanguage, languageNames } from '@shared/languages';
import { nameOf } from '@shared/names';
import { isOnChart, placeOf } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/activity';

/** As in booking-service (closes-before-start), for an activity that gives no time of its own. */
const usualNoticeHours = 12;

export const handle = overPhoto;

export async function loader({ params }: Route.LoaderArgs) {
  const path = `/activities/${encodeURIComponent(params.id)}`;
  const activity = await loadOrFail<ActivityDetail>(path);
  const [destinations, schedules, reviews, rules] = await Promise.all([
    loadOrNull<Destination[]>('/destinations'), loadOrNull<Schedule[]>(`${path}/schedules`),
    loadOrNull<Page<PublicReview>>(`${path}/reviews?size=5`), loadOrNull<CancellationRules>('/cancellation-policies'),
  ]);
  const steps = rules?.find(({ policy }) => policy === activity.cancellationPolicy)?.steps;
  return { activity, destination: destinations?.find(({ id }) => id === activity.destinationId), schedules, reviews, steps };
}

export function meta({ loaderData, params, matches, location }: Route.MetaArgs) {
  if (!loaderData) return [];
  const { activity, destination } = loaderData;
  const site = matches[0].loaderData;
  const language = isLanguage(params.lang) ? params.lang : pageLanguage(activity.originalLanguage);
  const { text } = textFor(activity.texts, activity.originalLanguage, language);
  const name = text?.title ?? activity.title;
  const image = activity.photos[0]?.large;
  return pageMeta({
    title: name,
    description: shorten(text?.summary),
    image,
    data: {
      '@type': 'TouristTrip',
      name,
      description: text?.summary,
      url: absolute(location.pathname, site),
      ...(image && { image: absolute(image, site) }),
      ...(activity.providerName && { provider: { '@type': 'Organization', name: activity.providerName } }),
      ...(destination && { itinerary: { '@type': 'Place', name: nameOf(destination, language) } }),
      offers: { '@type': 'Offer', price: toDinars(activity.priceAmount), priceCurrency: activity.priceCurrency, ...stars(activity.rating) },
    },
    pathname: location.pathname,
    site,
  });
}


export default function Activity({ loaderData: { activity, destination, schedules, reviews, steps } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { revalidate } = useRevalidator();
  const retry = () => void revalidate();
  const { text, language: written, isOriginal } = textFor(activity.texts, activity.originalLanguage, language);
  const inWritten = { lang: written, dir: directionOf(written) };
  const title = text?.title ?? activity.title;
  const [cover, ...photos] = activity.photos;
  const price = formatMoney(activity.priceAmount, activity.priceCurrency, language);
  const cancellation = activity.cancellationPolicy && (steps ? cancellationText(steps, language) : t('activity.policyUnavailable'));
  const place = placeOf(destination?.slug);
  const { latitude, longitude } = activity;
  const position = place && latitude != null && longitude != null && isOnChart(place, latitude, longitude)
    ? { place, mark: { id: activity.id, latitude, longitude, label: title } } : null;
  const texts = [
    [t('activity.included'), text?.included],
    [t('activity.excluded'), text?.excluded],
    [t('activity.requirements'), text?.requirements],
  ];
  return (
    <>
      <Hero photo={cover && (
        <img src={cover.medium} srcSet={photoWidths(cover)} sizes={heroSizes(74)} alt={t('activity.photo', { number: 1, title })} fetchPriority="high" className={heroPhoto} />
      )}>
        <h1 className="display max-w-4xl text-[clamp(2.25rem,7vw,5rem)]" {...inWritten}>{title}</h1>
        <p className="mt-4 text-lg">
          {formatLength(activity.durationMinutes, activity.trip?.nights, language)} · {t('activity.people', { min: activity.minParticipants, max: activity.maxParticipants })}
        </p>
        <RatingLine rating={activity.rating} className="mt-2 text-lg" />
      </Hero>
      <div className="page grid gap-12 py-12 sm:py-20 lg:grid-cols-[1fr_22rem] lg:gap-20">
        <article className="min-w-0">
          {isOriginal && <p className="mb-3 text-sm text-muted">{t('common.original')} · <span lang={written}>{languageNames[written]}</span></p>}
          <p className="max-w-2xl text-xl font-normal" {...inWritten}>{text?.summary}</p>
          <p className="mt-5 max-w-2xl whitespace-pre-line text-lg" {...inWritten}>{text?.description}</p>
          {activity.providerName && (
            <p className="mt-6">
              {t('activity.by')}{' '}
              <Link className="inline-flex min-h-6 items-center font-medium text-sea underline underline-offset-4" to={`/${language}/providers/${activity.providerId}`}><bdi>{activity.providerName}</bdi></Link>
              {' · '}{t('activity.verified')}
            </p>
          )}
          {activity.trip && <TripProgramme trip={activity.trip} text={text} written={written} />}
          {photos.length > 0 && (
            <ul className="mt-12 grid grid-cols-2 gap-3">
              {photos.map((photo, index) => (
                <li key={photo.id} className={photos.length % 2 === 1 && index === 0 ? 'col-span-2' : undefined}>
                  <a href={photo.large}>
                    <img src={photo.small} srcSet={photoWidths(photo)} sizes="(min-width: 64rem) 25rem, 50vw" loading="lazy"
                         alt={t('activity.photo', { number: index + 2, title })}
                         className={`w-full rounded-sm object-cover ${photos.length % 2 === 1 && index === 0 ? 'aspect-3/2' : 'aspect-4/5'}`} />
                  </a>
                </li>
              ))}
            </ul>
          )}
          <dl className="mt-14 grid gap-8 sm:grid-cols-2">
            {texts.map(([label, value]) => value && (
              <div key={label}><dt className="font-medium">{label}</dt><dd className="mt-1 whitespace-pre-line" {...inWritten}>{value}</dd></div>
            ))}
            <div><dt className="font-medium">{t('activity.languages')}</dt><dd className="mt-1">{activity.languages?.map((code) => spokenLanguage(code, language)).join(' · ')}</dd></div>
            {cancellation && <div><dt className="font-medium">{t('activity.cancellation')}</dt><dd className="mt-1">{cancellation}</dd></div>}
            <div><dt className="font-medium">{t('activity.notice')}</dt><dd className="mt-1">{t('activity.beforeStart', { period: formatPeriod(activity.bookingNoticeHours ?? usualNoticeHours, language) })}</dd></div>
          </dl>
          <section className="mt-14">
            <h2 className="display text-3xl">{t('activity.meetingPoint')}</h2>
            <p className="mt-3 whitespace-pre-line text-lg" {...inWritten}>{text?.meetingPoint}</p>
            {position && <div className="mt-6"><SeaChart place={position.place} language={language} marks={[position.mark]} /></div>}
            {latitude != null && longitude != null && <div className="mt-4"><Directions latitude={latitude} longitude={longitude} /></div>}
            {activity.pickup.length > 0 && (
              <div className="mt-8">
                <h3 className="text-xl">{t('pickup.offered')}</h3>
                <ul className="mt-3 list-disc space-y-1 ps-6">
                  {activity.pickup.map((one) => <li key={one.place}><bdi>{one.place}</bdi> — {t('pickup.before', { minutes: one.minutesBefore })}</li>)}
                </ul>
              </div>
            )}
          </section>
          <section id="dates" className="mt-14 scroll-mt-4">
            <h2 className="display mb-4 text-3xl">{t('activity.dates')}</h2>
            {schedules === null && <Notice onRetry={retry}>{t('error.unavailable')}</Notice>}
            {schedules?.length === 0 && <Notice>{t('activity.noDates')}</Notice>}
            {schedules && schedules.length > 0 && <ActivityDates key={JSON.stringify(schedules)} activityId={activity.id} price={activity.priceAmount} schedules={schedules} />}
          </section>
          <section className="mt-14">
            <h2 className="display mb-4 text-3xl">{t('activity.reviews')}</h2>
            {reviews === null && <Notice onRetry={retry}>{t('error.unavailable')}</Notice>}
            {reviews?.items.length === 0 && <Notice>{t('activity.noReviews')}</Notice>}
            <RatingLine rating={activity.rating} className="mb-4 text-lg" />
            {reviews && reviews.items.length > 0 && <ReviewList reviews={reviews.items} />}
            {reviews && reviews.totalPages > 1 && <Link className="button-quiet mt-6" to={`/${language}/activities/${activity.id}/reviews`}>{t('review.all')}</Link>}
          </section>
        </article>
        <aside className="hidden lg:block" aria-label={t('activity.price')}>
          <div className="sticky top-8 bg-surf p-7">
            <p><strong className="text-3xl font-semibold">{price}</strong> {t('activity.perPerson')}<Euros of={activity.priceAmount} className="block" /></p>
            <a href="#dates" className="button mt-6 min-h-12 w-full">{t('activity.seeDates')}</a>
            {cancellation && <p className="mt-3 text-sm">{cancellation}</p>}
          </div>
        </aside>
      </div>
      <div className="on-dark sticky bottom-0 z-10 flex items-center gap-4 bg-deep px-5 py-3 text-white lg:hidden">
        <p className="me-auto leading-tight"><strong className="text-xl font-semibold">{price}</strong><span className="block text-xs">{t('activity.perPerson')} <Euros of={activity.priceAmount} /></span></p>
        <a href="#dates" className="inline-flex min-h-12 items-center rounded-sm bg-sun px-5 font-medium text-deep">{t('activity.seeDates')}</a>
      </div>
    </>
  );
}

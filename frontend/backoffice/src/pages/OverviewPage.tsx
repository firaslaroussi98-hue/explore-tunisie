import { useQuery } from '@tanstack/react-query';
import { useState, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { api } from '@shared/api/client';
import type { ActivityLine, BookingsOverview, Page, ReviewsOverview } from '@shared/api/types';
import { Loading, Notice } from '@shared/components/Notice';
import { dayOf, formatDateTime, formatRating } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { useProblem } from '@shared/useProblem';
import { Loaded } from '../components/Loaded';
import { MonthFigures } from '../components/MonthFigures';

const link = 'inline-flex min-h-11 items-center text-sea underline underline-offset-4';

/** Where a provider starts: what waits for them, the next dates, and the figures of each month. Three services answer, each on its own. */
export function OverviewPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const problem = useProblem();
  const [today] = useState(() => dayOf(Date.now()));
  const bookings = useQuery({ queryKey: ['/provider/bookings/overview'], queryFn: () => api<BookingsOverview>('/provider/bookings/overview') });
  const reviews = useQuery({ queryKey: ['/provider/reviews/overview'], queryFn: () => api<ReviewsOverview>('/provider/reviews/overview') });
  const activities = useQuery({ queryKey: ['/provider/activities', 'overview'], queryFn: () => api<Page<ActivityLine>>('/provider/activities?size=100') });
  const all = [bookings, reviews, activities];

  const tasks: [string, ReactNode][] = [
    ...(bookings.data?.attendance ?? []).map((session): [string, ReactNode] => [session.scheduleId, (
      <>
        <Link className={link} to={`/${language}/sessions/${session.scheduleId}`}>{t('overview.attendance')}</Link>
        <p><bdi>{session.activityTitle}</bdi> · {formatDateTime(session.startAt, language)} · {t('overview.bookings', { number: session.bookings })}</p>
      </>
    )]),
    ...(activities.data?.items ?? []).filter((activity) => activity.status === 'REJECTED' || (activity.published && activity.openStatus === 'REJECTED'))
      .map((activity): [string, ReactNode] => [activity.id, (
        <>
          <Link className={link} to={`/${language}/activities/${activity.id}`}>{t('overview.correct')}</Link>
          <p><bdi>{activity.title ?? t('activity.untitled')}</bdi></p>
        </>
      )]),
    ...(reviews.data?.unanswered ? [['reviews', (
      <Link className={link} to={`/${language}/reviews`}>{t('overview.answer', { number: reviews.data.unanswered })}</Link>
    )] as [string, ReactNode]] : []),
  ];

  return (
    <div className="max-w-3xl space-y-12">
      <h1 className="text-4xl">{t('nav.overview')}</h1>
      <section>
        <h2 className="mb-4 text-2xl">{t('overview.todo')}</h2>
        {tasks.length > 0 && <ul className="divide-y divide-line border-y border-line">{tasks.map(([key, task]) => <li key={key} className="py-3">{task}</li>)}</ul>}
        {all.some((query) => query.isPending) && <Loading />}
        {all.filter((query) => query.isError).map((query, index) => <Notice key={index} onRetry={() => void query.refetch()}>{problem(query.error)}</Notice>)}
        {tasks.length === 0 && all.every((query) => query.isSuccess) && <Notice>{t('overview.nothing')}</Notice>}
      </section>
      <section>
        <h2 className="mb-4 text-2xl">{t('overview.next')}</h2>
        <Loaded query={bookings}>
          {({ next }) => (next.length === 0
            ? <><Notice>{t('overview.noDates')}</Notice><Link className={`${link} mt-2`} to={`/${language}/sessions/new`}>{t('sessions.new')}</Link></>
            : (
              <ul className="divide-y divide-line border-y border-line">
                {next.map((session) => (
                  <li key={session.id} className="py-3">
                    <Link className={link} to={`/${language}/sessions/${session.id}`}><bdi>{session.activityTitle}</bdi></Link>
                    <p className="first-letter:uppercase">{formatDateTime(session.startAt, language)}</p>
                    <p className="text-muted">{t('sessions.taken', { reserved: session.reserved, capacity: session.capacity })}</p>
                  </li>
                ))}
              </ul>
            ))}
        </Loaded>
      </section>
      <section>
        <h2 className="mb-2 text-2xl">{t('overview.months')}</h2>
        {reviews.data?.averageRating !== undefined && reviews.data.totalReviews > 0 && (
          <p className="mb-4">{t('overview.rating', { rating: formatRating(reviews.data.averageRating, language), total: reviews.data.totalReviews })}</p>
        )}
        <MonthFigures today={today} />
      </section>
    </div>
  );
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';
import { PersonalPage } from '@/components/PersonalPage';
import { Stars } from '@/components/Reviews';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { api, ApiError } from '@shared/api/client';
import type { BookingReview, MyReview } from '@shared/api/types';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { Loading, Notice } from '@shared/components/Notice';
import { formatDateTime } from '@shared/format';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/review';

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return [
    ...pageMeta({ title: createI18n(language, '').t('review.title'), pathname: location.pathname, site: matches[0].loaderData }),
    { name: 'robots', content: 'noindex' },
  ];
}

export default function ReviewPage() {
  const { t } = useTranslation();
  const { id = '' } = useParams();
  const language = useLanguage();
  return (
    <PersonalPage title={t('review.title')}>
      <BookingReviewed key={id} id={id} />
      <p className="mt-10"><Link className="inline-flex min-h-11 items-center text-sea underline underline-offset-4" to={`/${language}/bookings/${id}`}>{t('review.booking')}</Link></p>
    </PersonalPage>
  );
}

function BookingReviewed({ id }: { id: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const path = `/bookings/${encodeURIComponent(id)}/review`;
  const query = useQuery({
    queryKey: [path], queryFn: () => api<BookingReview>(path),
    retry: (count, error) => count < 1 && !(error instanceof ApiError && error.status < 500),
  });
  const remove = useMutation({
    mutationFn: (review: string) => api(`/reviews/${review}`, { method: 'DELETE' }),
    onSettled: () => queries.invalidateQueries({ queryKey: [path] }),
  });
  if (query.isPending) return <Loading />;
  const found = query.data;
  if (!found) {
    const missing = query.error instanceof ApiError && (query.error.status === 404 || query.error.status === 400);
    return missing ? <Notice>{t('review.notYet')}</Notice> : <Notice onRetry={() => void query.refetch()}>{t('error.unavailable')}</Notice>;
  }
  return (
    <div className="max-w-2xl space-y-6">
      {found.activityTitle && <h2 className="text-2xl"><Link className="underline-offset-4 hover:underline" to={`/${language}/activities/${found.activityId}`}><bdi>{found.activityTitle}</bdi></Link></h2>}
      {found.open && <Form booking={id} until={found.until} onSent={(review) => queries.setQueryData<BookingReview>([path], { ...found, open: false, review })} onRefused={() => void query.refetch()} />}
      {found.review && (
        <>
          <p role="status" className="bg-surf p-5">{t(`review.status.${found.review.status}`)}</p>
          <div className="space-y-2">
            <p className="font-medium"><Stars rating={found.review.rating} />{t('activity.rating', { rating: found.review.rating })}</p>
            {found.review.comment && <p dir="auto" className="whitespace-pre-line break-words">{found.review.comment}</p>}
          </div>
          {found.review.reply && (
            <div className="space-y-2 border-s-4 border-line ps-5">
              <p className="font-medium">{t('review.reply')}</p>
              <p dir="auto" className="whitespace-pre-line break-words">{found.review.reply}</p>
            </div>
          )}
          <ConfirmDialog action={t('review.delete')} question={t('review.deleteHint')} disabled={remove.isPending} onConfirm={() => remove.mutate(found.review!.id)} />
        </>
      )}
      {!found.open && !found.review && <Notice>{t(remove.isSuccess ? 'review.deleted' : found.until ? 'review.closed' : 'review.tooOld')}</Notice>}
      <Failure error={remove.error} />
    </div>
  );
}

interface FormProps {
  booking: string;
  until: string | undefined;
  onSent: (review: MyReview) => void;
  onRefused: () => void;
}

function Form({ booking, until, onSent, onRefused }: FormProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const send = useMutation({
    mutationFn: (review: { rating: number; comment: string }) =>
      api<MyReview>('/reviews', { method: 'POST', body: JSON.stringify({ bookingId: booking, ...review }) }),
    onSuccess: onSent,
    // Perhaps another tab was faster: then the page shows that review. Typed text is kept in every other case.
    onError: (error) => { if (error instanceof ApiError && error.code === 'REVIEW_ALREADY_EXISTS') onRefused(); },
  });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    send.mutate({ rating: Number(data.get('rating')), comment: String(data.get('comment')) });
  };
  return (
    <form onSubmit={submit} className="space-y-6">
      <fieldset>
        <legend className="mb-2 font-medium">{t('review.rating')}</legend>
        <div className="space-y-1">
          {[5, 4, 3, 2, 1].map((rating) => (
            <label key={rating} className="flex min-h-11 cursor-pointer items-center gap-3">
              <input type="radio" name="rating" value={rating} required className="size-5 accent-sea" />
              <span><Stars rating={rating} />{t(`review.words.${rating}`)}</span>
            </label>
          ))}
        </div>
      </fieldset>
      <label className="block">
        <span className="mb-1 block font-medium">{t('review.comment')}</span>
        <span id="comment-hint" className="mb-2 block text-sm text-muted">{t('review.commentHint')}</span>
        <textarea name="comment" rows={6} maxLength={2000} dir="auto" className="input" aria-describedby="comment-hint" />
      </label>
      <p>{t('review.rules')} {until && t('review.until', { date: formatDateTime(until, language) })}</p>
      <button className="button" disabled={send.isPending}>{t('review.send')}</button>
      <Failure error={send.error} />
    </form>
  );
}

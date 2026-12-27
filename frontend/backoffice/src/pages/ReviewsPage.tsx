import { useMutation, useQueryClient } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { ReportTarget, StaffReview } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { formatDate } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { StatusFilter } from '../components/StatusFilter';
import { useList } from '../lib/useList';

const queues = { PENDING: '/admin/reviews/pending', REPLIES: '/admin/reviews/replies/pending', REPORTED: '/admin/reviews/reported', REFUSED: '/admin/reviews/refused' };
type Queue = keyof typeof queues;

/** New reviews, new answers of providers, what visitors reported, and what was refused: that can still be published. */
export function ReviewsPage() {
  const { t } = useTranslation();
  const wanted = useSearchParams()[0].get('status') ?? '';
  const queue = wanted in queues ? wanted as Queue : 'PENDING';
  const query = useList<StaffReview>(queues[queue]);
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.staff/reviews')}</h1>
      <StatusFilter of="reviews" statuses={Object.keys(queues)} current={queue} />
      <List key={queue} query={query} empty={t(queue === 'REFUSED' ? 'reviews.noneRefused' : 'reviews.empty')}>{(review) => <Review review={review} queue={queue} />}</List>
    </>
  );
}

function Review({ review, queue }: { review: StaffReview; queue: Queue }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const decide = useMutation({
    mutationFn: ({ path, ...decision }: { path: string; status?: string; target?: ReportTarget; decision?: string; reportIds?: string[]; moderatorNotes?: string; reason?: string }) =>
      api(`/admin/reviews/${review.id}/${path}`, { method: 'POST', body: JSON.stringify(decision) }),
    onSettled: () => queries.invalidateQueries({ queryKey: [queues[queue]] }),
  });
  const moderation = (path: string) => (
    <div className="flex flex-wrap gap-3">
      <button type="button" className="button" disabled={decide.isPending} onClick={() => decide.mutate({ path, status: 'APPROVED' })}>{t('staff.approve')}</button>
      <ReasonDialog action={t('staff.reject')} hint={t('staff.reasonInternal')} maxLength={500} disabled={decide.isPending}
                    onConfirm={(moderatorNotes) => decide.mutate({ path, status: 'REJECTED', moderatorNotes })} />
    </div>
  );
  /** With the reason of the refusal, so that nobody takes a decision back without having read it. */
  const refused = (target: ReportTarget, status: string | undefined, notes: string | undefined): ReactNode => queue === 'REFUSED' && status === 'REJECTED' && (
    <div className="space-y-3 border-s-4 border-sun ps-4">
      <p className="font-medium">{t(`reviews.refused.${target}`)}</p>
      {notes && <p className="whitespace-pre-line break-words" dir="auto">{notes}</p>}
      <ReasonDialog action={t(`reviews.publish.${target}`)} hint={t('staff.reasonInternal')} warning={t('reviews.publishHint')} maxLength={500} disabled={decide.isPending}
                    onConfirm={(reason) => decide.mutate({ path: 'publication', target, reason })} />
    </div>
  );
  /** One decision for all reports about the same text. It names them: one that arrives meanwhile keeps waiting. */
  const reported = (target: ReportTarget): ReactNode => {
    const reports = review.reports.filter((report) => report.target === target);
    if (queue !== 'REPORTED' || reports.length === 0) return null;
    const settle = { path: 'reports/decision', target, reportIds: reports.map((report) => report.id) };
    return (
      <div className="space-y-3 border-s-4 border-sun ps-4">
        <p className="font-medium">{t('reviews.reports', { number: reports.length })}</p>
        <ul className="space-y-2">
          {reports.map((report) => (
            <li key={report.id}><span dir="auto" className="block whitespace-pre-line break-words">{report.reason}</span><span className="text-sm text-muted">{formatDate(report.createdAt, language)}</span></li>
          ))}
        </ul>
        <div className="flex flex-wrap gap-3">
          <button type="button" className="button" disabled={decide.isPending} onClick={() => decide.mutate({ ...settle, decision: 'KEEP' })}>{t(`reviews.keep.${target}`)}</button>
          <ReasonDialog action={t(`reviews.remove.${target}`)} hint={t('staff.reasonInternal')} maxLength={500} disabled={decide.isPending}
                        onConfirm={(moderatorNotes) => decide.mutate({ ...settle, decision: 'REMOVE', moderatorNotes })} />
        </div>
      </div>
    );
  };
  return (
    <article className="space-y-3">
      <h2 className="text-lg">{t('reviews.rating', { rating: review.rating })}</h2>
      {review.comment ? <p className="whitespace-pre-line break-words" dir="auto">{review.comment}</p> : <p className="text-muted">{t('reviews.noComment')}</p>}
      <p className="text-sm text-muted">
        {formatDate(review.createdAt, language)} · <a className="inline-block py-1 text-sea underline" href={`/${language}/activities/${review.activityId}`}><bdi>{review.activityTitle ?? t('reviews.activity')}</bdi></a>
      </p>
      {queue === 'PENDING' && moderation('moderation')}
      {reported('REVIEW')}
      {refused('REVIEW', review.status, review.notes)}
      {review.reply && queue !== 'PENDING' && (
        <div className="space-y-3 border-s-4 border-line ps-4">
          <h3 className="font-medium">{t('reviews.reply')}</h3>
          <p className="whitespace-pre-line break-words" dir="auto">{review.reply.text}</p>
          {queue === 'REPLIES' && moderation('reply/moderation')}
          {reported('REPLY')}
          {refused('REPLY', review.reply.status, review.replyNotes)}
        </div>
      )}
      <Failure error={decide.error} />
    </article>
  );
}

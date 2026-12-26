import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { api } from '@shared/api/client';
import type { ProviderReview } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { ReportReview } from '@shared/components/ReportReview';
import { formatMonth } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { Status } from '../components/Status';
import { useList } from '../lib/useList';

const path = '/provider/reviews';

export function ProviderReviewsPage() {
  const { t } = useTranslation();
  const query = useList<ProviderReview>(path);
  return (
    <>
      <h1 className="mb-4 text-4xl">{t('nav.reviews')}</h1>
      <p className="mb-6 max-w-prose">{t('reviews.providerHint')}</p>
      <List query={query} empty={t('reviews.none')}>{(review) => <Review review={review} />}</List>
    </>
  );
}

function Review({ review }: { review: ProviderReview }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const reply = useMutation({
    mutationFn: (text: string) => api(`${path}/${review.id}/reply`, { method: 'POST', body: JSON.stringify({ text }) }),
    onSettled: () => queries.invalidateQueries({ queryKey: [path] }),
  });
  return (
    <article className="space-y-3">
      <h2 className="text-lg">{t('reviews.rating', { rating: review.rating })}</h2>
      {review.comment ? <p className="whitespace-pre-line break-words" dir="auto">{review.comment}</p> : <p className="text-muted">{t('reviews.noComment')}</p>}
      <p className="text-sm text-muted"><bdi>{review.activityTitle}</bdi>{review.outingMonth && ` · ${formatMonth(review.outingMonth, language)}`}</p>
      {review.reply ? (
        <div className="space-y-2 border-s-4 border-line ps-4">
          <h3 className="flex flex-wrap items-center gap-3 font-medium">{t('reviews.yourReply')} <Status of="reply" value={review.reply.status} /></h3>
          <p className="whitespace-pre-line break-words" dir="auto">{review.reply.text}</p>
          {review.reply.status === 'REJECTED' && <p className="text-sm text-muted">{t('reviews.replyRefused')}</p>}
        </div>
      ) : (
        <ReasonDialog action={t('reviews.answer')} hint={t('reviews.answerHint')} warning={t('reviews.answerOnce')} disabled={reply.isPending} onConfirm={(text) => reply.mutate(text)} />
      )}
      <Failure error={reply.error} />
      <div><ReportReview review={review.id} target="REVIEW" /></div>
    </article>
  );
}

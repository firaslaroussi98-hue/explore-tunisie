import { useMutation } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { api } from '@shared/api/client';
import type { ModeratedReview } from '@shared/api/types';
import { formatDate } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Failure } from '@shared/components/Failure';
import { List } from '../components/List';
import { ReasonDialog } from '../components/ReasonDialog';
import { useList } from '../lib/useList';

export function ReviewsPage() {
  const { t } = useTranslation();
  const query = useList<ModeratedReview>('/admin/reviews/pending');
  return (
    <>
      <h1 className="mb-6 text-4xl">{t('nav.staff/reviews')}</h1>
      <List query={query} empty={t('reviews.empty')}>{(review) => <Review review={review} />}</List>
    </>
  );
}

function Review({ review }: { review: ModeratedReview }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const moderate = useMutation({
    mutationFn: (decision: { status: string; moderatorNotes?: string }) =>
      api(`/admin/reviews/${review.id}/moderation`, { method: 'POST', body: JSON.stringify(decision) }),
  });
  return (
    <article className="space-y-3">
      <h2 className="text-lg">{t('reviews.rating', { rating: review.rating })}</h2>
      <p className="whitespace-pre-line" dir="auto">{review.comment}</p>
      <p className="text-sm text-muted">
        {formatDate(review.createdAt, language)} · <a className="text-sea underline" href={`/${language}/activities/${review.activityId}`}>{t('reviews.activity')}</a>
      </p>
      <div className="flex flex-wrap gap-3">
        <button type="button" className="button" disabled={moderate.isPending} onClick={() => moderate.mutate({ status: 'APPROVED' })}>{t('staff.approve')}</button>
        <ReasonDialog action={t('staff.reject')} hint={t('staff.reasonInternal')} disabled={moderate.isPending}
                      onConfirm={(moderatorNotes) => moderate.mutate({ status: 'REJECTED', moderatorNotes })} />
      </div>
      <Failure error={moderate.error} />
    </article>
  );
}

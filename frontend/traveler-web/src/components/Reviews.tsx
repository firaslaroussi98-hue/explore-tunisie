import { useTranslation } from 'react-i18next';
import { useLocation } from 'react-router';
import { useCarry } from '@/components/Hotel';
import type { PublicReview, Rating as Average, ReportTarget } from '@shared/api/types';
import { ReportReview, reportLink } from '@shared/components/ReportReview';
import { formatMonth, formatRating } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { useSession } from '@shared/useSession';

/** Nothing without reviews: a new activity is not a bad one. */
export function RatingLine({ rating, className }: { rating: Average | undefined; className?: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  if (!rating || rating.count === 0) return null;
  return (
    <p className={className}>
      <span aria-hidden="true">★ </span>{t('activity.rating', { rating: formatRating(rating.average, language) })} · {t('review.total', { total: rating.count })}
    </p>
  );
}

/** @param titles for a list about several activities; without links, because some of them may be offline by now */
export function ReviewList({ reviews, titles = false }: { reviews: PublicReview[]; titles?: boolean }) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <ul className="max-w-2xl divide-y divide-line border-y border-line">
      {reviews.map((review) => (
        <li key={review.id} className="space-y-2 py-6">
          <p className="font-medium"><Stars rating={review.rating} />{t('activity.rating', { rating: review.rating })}</p>
          {titles && review.activityTitle && (
            <p className="font-medium"><bdi>{review.activityTitle}</bdi></p>
          )}
          {review.comment && <p dir="auto" className="whitespace-pre-line break-words">{review.comment}</p>}
          <p className="text-sm text-muted">{t('review.verified')}{review.outingMonth && ` · ${formatMonth(review.outingMonth, language)}`}</p>
          <Report review={review.id} target="REVIEW" />
          {review.reply && (
            <div className="ms-5 space-y-2 border-s-4 border-line ps-5 pt-1">
              <p className="font-medium">{t('review.reply')}</p>
              <p dir="auto" className="whitespace-pre-line break-words">{review.reply}</p>
              <Report review={review.id} target="REPLY" />
            </div>
          )}
        </li>
      ))}
    </ul>
  );
}

export function Stars({ rating }: { rating: number }) {
  return <span aria-hidden="true" className="me-2 tracking-wide">{'★'.repeat(rating)}{'☆'.repeat(5 - rating)}</span>;
}

function Report({ review, target }: { review: string; target: ReportTarget }) {
  const { t } = useTranslation();
  const { pathname, search } = useLocation();
  const carry = useCarry();
  const { data: session } = useSession();
  if (session?.authenticated) return <ReportReview review={review} target={target} />;
  return <a className={reportLink} href={`/login?returnTo=${encodeURIComponent(carry(pathname + search))}`}>{t(`report.${target}`)}</a>;
}

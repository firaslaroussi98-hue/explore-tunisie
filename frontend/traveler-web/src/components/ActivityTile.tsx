import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { photoWidths, textFor } from '@shared/activity';
import { Euros } from '@/components/Euros';
import { RatingLine } from '@/components/Reviews';
import type { ActivitySummary } from '@shared/api/types';
import { formatLength, formatMoney } from '@shared/format';
import { languageNames } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';

interface Props {
  activity: ActivitySummary;
  /** Proportions of the photo. */
  shape: string;
  sizes: string;
  /** The number of its mark on the chart. */
  number?: number;
  heading?: 'h2' | 'h3';
  /** Probably visible at once, so it does not wait for the scripts. */
  first?: boolean;
}

export function ActivityTile({ activity, shape, sizes, number, heading: Heading = 'h3', first = false }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { text, language: written, isOriginal } = textFor(activity.texts, activity.originalLanguage, language);
  const { photo } = activity;
  return (
    <article className="group relative">
      <div className={`relative bg-surf sm:rounded-sm ${shape}`}>
        {photo && (
          <img src={photo.small} srcSet={photoWidths(photo)} sizes={sizes}
               alt="" loading={first ? 'eager' : 'lazy'} fetchPriority={first ? 'high' : 'auto'} className="absolute inset-0 size-full object-cover sm:rounded-sm" />
        )}
        {number !== undefined && (
          <span aria-hidden="true" className="absolute start-3 top-3 grid size-9 place-items-center rounded-full border-2 border-mark bg-white font-semibold text-mark">{number}</span>
        )}
      </div>
      <div className="px-5 pt-4 sm:px-0">
        <Heading className="text-xl leading-snug sm:text-2xl">
          <Link className="after:absolute after:inset-0 group-hover:underline" to={`/${language}/activities/${activity.id}`}>
            <bdi lang={written}>{text?.title}</bdi>
          </Link>
        </Heading>
        <p className="mt-1 text-muted">
          {formatLength(activity.durationMinutes, activity.nights, language)} · {formatMoney(activity.priceAmount, activity.priceCurrency, language)} <Euros of={activity.priceAmount} /> {t('activity.perPerson')}
        </p>
        {activity.distanceKm != null && <p className="mt-1">{activity.distanceKm === 0 ? t('near.close') : t('near.distance', { km: activity.distanceKm })}</p>}
        <RatingLine rating={activity.rating} className="mt-1" />
        {isOriginal && <p className="mt-1 text-sm text-muted">{t('common.original')} · <span lang={written}>{languageNames[written]}</span></p>}
      </div>
    </article>
  );
}

/** Below 40rem it is less than the real width: on a sharp phone screen the medium copy is enough. */
export const gridSizes = '(min-width: 80rem) 25rem, (min-width: 64rem) 33vw, (min-width: 40rem) 50vw, 75vw';

export function ActivityGrid({ activities, numbered = false, heading, atTop = false }: { activities: ActivitySummary[]; numbered?: boolean; heading?: 'h2' | 'h3'; atTop?: boolean }) {
  return (
    <ul className="-mx-5 grid gap-10 sm:mx-0 sm:grid-cols-2 sm:gap-x-6 sm:gap-y-12 lg:grid-cols-3">
      {activities.map((activity, index) => (
        <li key={activity.id}>
          <ActivityTile activity={activity} shape="aspect-4/3 sm:aspect-4/5" sizes={gridSizes} heading={heading} first={atTop && index === 0}
                        number={numbered && activity.latitude != null ? index + 1 : undefined} />
        </li>
      ))}
    </ul>
  );
}

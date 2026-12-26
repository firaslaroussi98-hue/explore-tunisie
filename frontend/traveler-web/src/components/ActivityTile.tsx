import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { textFor } from '@shared/activity';
import type { ActivitySummary } from '@shared/api/types';
import { formatDuration, formatMoney } from '@shared/format';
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
}

export function ActivityTile({ activity, shape, sizes, number, heading: Heading = 'h3' }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { text, language: written, isOriginal } = textFor(activity.texts, activity.originalLanguage, language);
  const { photo } = activity;
  return (
    <article className="group relative">
      <div className={`relative bg-surf sm:rounded-sm ${shape}`}>
        {photo && (
          <img src={photo.small} srcSet={`${photo.small} 480w, ${photo.medium} 960w, ${photo.large} 1600w`} sizes={sizes}
               alt="" loading="lazy" className="absolute inset-0 size-full object-cover sm:rounded-sm" />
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
          {formatDuration(activity.durationMinutes, language)} · {formatMoney(activity.priceAmount, activity.priceCurrency, language)} {t('activity.perPerson')}
        </p>
        {isOriginal && <p className="mt-1 text-sm text-muted">{t('common.original')} · <span lang={written}>{languageNames[written]}</span></p>}
      </div>
    </article>
  );
}

export const gridSizes = '(min-width: 80rem) 25rem, (min-width: 64rem) 33vw, (min-width: 40rem) 50vw, 100vw';

export function ActivityGrid({ activities, numbered = false, heading }: { activities: ActivitySummary[]; numbered?: boolean; heading?: 'h2' | 'h3' }) {
  return (
    <ul className="-mx-5 grid gap-10 sm:mx-0 sm:grid-cols-2 sm:gap-x-6 sm:gap-y-12 lg:grid-cols-3">
      {activities.map((activity, index) => (
        <li key={activity.id}>
          <ActivityTile activity={activity} shape="aspect-4/3 sm:aspect-4/5" sizes={gridSizes} heading={heading}
                        number={numbered && activity.latitude != null ? index + 1 : undefined} />
        </li>
      ))}
    </ul>
  );
}

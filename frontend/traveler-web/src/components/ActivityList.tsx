import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { textFor } from '@shared/activity';
import type { ActivitySummary } from '@shared/api/types';
import { formatDuration, formatMoney } from '@shared/format';
import { directionOf, languageNames } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';

export function ActivityList({ activities }: { activities: ActivitySummary[] }) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <ul className="divide-y divide-line border-y border-line">
      {activities.map((activity) => {
        const { text, language: written, isOriginal } = textFor(activity.texts, activity.originalLanguage, language);
        return (
        <li key={activity.id} className="relative flex flex-wrap items-baseline justify-between gap-x-8 gap-y-2 py-5">
          {activity.photo && (
            <img src={activity.photo.small} alt="" loading="lazy" className="aspect-4/3 w-full self-start rounded-md object-cover sm:w-48" />
          )}
          <div className="min-w-0 flex-1 basis-72">
            <h3 className="text-xl">
              <Link className="after:absolute after:inset-0 hover:text-sea" to={`/${language}/activities/${activity.id}`}>
                <bdi lang={written}>{text?.title}</bdi>
              </Link>
            </h3>
            <p className="mt-1 text-muted" lang={written} dir={directionOf(written)}>{text?.summary}</p>
            {isOriginal && <p className="mt-1 text-sm text-muted">{t('common.original')} · <span lang={written}>{languageNames[written]}</span></p>}
          </div>
          <p>
            <span className="text-muted">{formatDuration(activity.durationMinutes, language)} · {t('activity.from')} </span>
            <strong className="font-medium">{formatMoney(activity.priceAmount, activity.priceCurrency, language)}</strong>
          </p>
        </li>
        );
      })}
    </ul>
  );
}

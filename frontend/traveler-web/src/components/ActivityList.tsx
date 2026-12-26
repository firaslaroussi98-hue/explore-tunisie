import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { ActivitySummary } from '@shared/api/types';
import { formatDuration, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

export function ActivityList({ activities }: { activities: ActivitySummary[] }) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <ul className="divide-y divide-line border-y border-line">
      {activities.map((activity) => (
        <li key={activity.id} className="relative flex flex-wrap items-baseline justify-between gap-x-8 gap-y-2 py-5">
          <div className="min-w-0 flex-1 basis-72">
            <h3 className="text-xl">
              <Link className="after:absolute after:inset-0 hover:text-sea" to={`/${language}/activities/${activity.id}`}>
                <bdi>{activity.title}</bdi>
              </Link>
            </h3>
            {activity.summary && <p className="mt-1 text-muted" dir="auto">{activity.summary}</p>}
          </div>
          <p>
            <span className="text-muted">{formatDuration(activity.durationMinutes, language)} · {t('activity.from')} </span>
            <strong className="font-medium">{formatMoney(activity.priceAmount, activity.priceCurrency, language)}</strong>
          </p>
        </li>
      ))}
    </ul>
  );
}

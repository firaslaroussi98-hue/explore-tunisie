import type { UseQueryResult } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { ActivityLine, Page } from '@shared/api/types';
import { formatDateTime, formatDuration, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from './List';
import { Status } from './Status';

/** The same list for a provider and for the staff. */
export function ActivityLines({ query, empty, staff = false }: { query: UseQueryResult<Page<ActivityLine>>; empty: string; staff?: boolean }) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <List query={query} empty={empty}>
      {(activity) => (
        <div className="relative flex gap-4">
          {activity.photo
            ? <img src={activity.photo.small} alt="" className="h-20 w-24 shrink-0 rounded-md object-cover" />
            : <div className="h-20 w-24 shrink-0 rounded-md bg-line" />}
          <div className="min-w-0 flex-1">
            <h2 className="text-lg">
              <Link className="after:absolute after:inset-0 hover:text-sea" to={activity.id}><bdi>{activity.title ?? t('activity.untitled')}</bdi></Link>
            </h2>
            <p className="text-muted">
              {[
                staff ? activity.providerName : '',
                activity.durationMinutes ? formatDuration(activity.durationMinutes, language) : '',
                activity.priceAmount ? formatMoney(activity.priceAmount, activity.priceCurrency, language) : '',
              ].filter(Boolean).join(' · ')}
            </p>
            {staff && activity.submittedAt && <p className="text-muted">{t('staff.submitted', { date: formatDateTime(activity.submittedAt, language) })}</p>}
            <ActivityStatus activity={activity} open={activity.openStatus} published={activity.published} />
          </div>
        </div>
      )}
    </List>
  );
}

/** A public activity may have a change with a state of its own. */
export function ActivityStatus({ activity, open, published }: { activity: { status: string }; open: string | undefined; published: boolean | undefined }) {
  return (
    <p className="mt-1 flex flex-wrap gap-2">
      <Status of="activity" value={activity.status} />
      {published && activity.status !== 'ARCHIVED' && <Status of="change" value={open} />}
    </p>
  );
}

import { useMutation, useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';
import { textFor } from '@shared/activity';
import { api } from '@shared/api/client';
import type { ActivityWork } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { ActivityStatus } from '../components/ActivityLines';
import { ActivityVersion } from '../components/ActivityVersion';
import { Failure } from '@shared/components/Failure';
import { Loaded } from '../components/Loaded';
import { ReasonDialog } from '@shared/components/ReasonDialog';

export function ReviewActivityPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const { id = '' } = useParams();
  const path = `/admin/activities/${encodeURIComponent(id)}`;
  const query = useQuery({ queryKey: [path], queryFn: () => api<ActivityWork>(path) });
  return (
    <>
      <p className="mb-4"><Link className="text-sea underline" to={`/${language}/staff/activities`}>{t('staff.allActivities')}</Link></p>
      <Loaded query={query}>{(activity) => <Review path={path} activity={activity} />}</Loaded>
    </>
  );
}

function Review({ path, activity }: { path: string; activity: ActivityWork }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const act = useMutation({
    mutationFn: ({ action, ...body }: { action: string; reason?: string; version?: number }) =>
      api(`${path}/${action}`, { method: 'POST', body: JSON.stringify(body) }),
  });
  // The server refuses a decision about anything else than what is shown here.
  const { version, open, live, status } = activity;
  const waiting = open?.status === 'PENDING_REVIEW';
  // A draft is the provider's own business until it is sent.
  const shown = waiting ? open.content : live;
  return (
    <div className="max-w-4xl space-y-10">
      <div className="space-y-4">
        <h1 className="text-4xl"><bdi>{shown && textFor(shown.texts, shown.originalLanguage, language).text?.title || t('activity.untitled')}</bdi></h1>
        <ActivityStatus activity={activity} open={waiting ? open.status : undefined} published={!!live} />
        <p className="text-muted">
          {activity.providerName && <bdi>{activity.providerName}</bdi>}
          {activity.providerName && waiting && ' · '}
          {waiting && open.submittedAt && <>{t('staff.submitted', { date: formatDateTime(open.submittedAt, language) })}</>}
        </p>
        {status === 'PUBLISHED' && <p><a className="text-sea underline" href={`/${language}/activities/${activity.id}`}>{t('activity.seePublic')}</a></p>}
        {waiting && status === 'SUSPENDED' && <Notice>{t('staff.approvalEndsSuspension')}</Notice>}
      </div>
      {shown ? <ActivityVersion content={shown} photos={activity.photos} before={waiting ? live : undefined} /> : <Notice>{t('staff.nothingSent')}</Notice>}
      <section className="space-y-4 border-t border-line pt-8">
        <div className="flex flex-wrap gap-3">
          {waiting && (
            <>
              <button type="button" className="button" disabled={act.isPending} onClick={() => act.mutate({ action: 'publish', version })}>{t('staff.approve')}</button>
              <ReasonDialog action={t('staff.reject')} hint={t('staff.reasonProvider')} maxLength={500} disabled={act.isPending}
                            onConfirm={(reason) => act.mutate({ action: 'reject', reason, version })} />
            </>
          )}
          {status === 'PUBLISHED' && (
            <ReasonDialog action={t('staff.suspendActivity')} hint={t('staff.reasonProvider')} maxLength={500} disabled={act.isPending}
                          onConfirm={(reason) => act.mutate({ action: 'suspend', reason })} />
          )}
          {status === 'SUSPENDED' && (
            <button type="button" className="button-quiet" disabled={act.isPending} onClick={() => act.mutate({ action: 'reinstate' })}>{t('staff.reactivate')}</button>
          )}
        </div>
        <Failure error={act.error} />
      </section>
      <section>
        <h2 className="mb-4 text-2xl">{t('activity.history')}</h2>
        <ol className="space-y-3">
          {activity.history.map((event) => (
            <li key={event.at + event.action}>
              {t(`activity.action.${event.action}`)} <span className="text-muted">· {formatDateTime(event.at, language)}</span>
              {event.reason && <p className="whitespace-pre-line text-muted" dir="auto">{event.reason}</p>}
            </li>
          ))}
        </ol>
      </section>
    </div>
  );
}

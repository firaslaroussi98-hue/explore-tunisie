import { useInfiniteQuery } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import { Failure } from '@shared/components/Failure';
import { Notice } from '@shared/components/Notice';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from '../components/Loaded';
import { areas, numberPattern, type Area } from '../lib/areas';
import { readLog, type LogEntry, type LogPart } from '../lib/auditLog';

const failures = ['FAILED_EVENT_HANDLED', 'FAILED_EVENT_FAILED_AGAIN', 'FAILED_EVENT_GIVEN_UP'];
const actions: Record<Area, string[]> = {
  identity: ['PROVIDER_APPLICATION_APPROVED', 'PROVIDER_APPLICATION_REJECTED', 'PROVIDER_APPLICATION_CHANGES_REQUESTED', 'PROVIDER_DOCUMENT_OPENED',
    'PROVIDER_SUSPENDED', 'PROVIDER_REACTIVATED', 'USER_BLOCKED', 'USER_UNBLOCKED', 'ACCOUNT_CLOSED', 'ACCOUNT_RESTORED',
    'PROVIDER_NAME_ACCEPTED', 'PROVIDER_NAME_REFUSED', 'PROVIDER_STAYS_APPROVED', 'PROVIDER_STAYS_REJECTED',
    'PROVIDER_STAYS_CHANGES_REQUESTED', 'PROVIDER_STAYS_WITHDRAWN', 'PARTNER_ACCEPTED', 'PARTNER_REFUSED', 'PARTNER_SUSPENDED',
    'PARTNER_REACTIVATED'],
  catalog: ['ACTIVITY_APPROVED', 'ACTIVITY_REJECTED', 'ACTIVITY_SUSPENDED', 'ACTIVITY_REINSTATED', 'CATEGORY_CREATED', 'CATEGORY_CHANGED',
    'CATEGORY_RESTORED',
    'DESTINATION_CREATED', 'DESTINATION_CHANGED', 'DESTINATION_RESTORED',
    'DESTINATION_PHOTO_ADDED', 'DESTINATION_PHOTO_CHANGED', 'DESTINATION_PHOTO_REMOVED'],
  booking: ['BOOKING_CANCELLED', 'SESSION_CANCELLED'],
  payment: ['PAYMENT_CHECKED', 'PAYMENT_ATTEMPT_CLOSED', 'REFUND_SENT_AGAIN', 'REFUND_COMPLETED_BY_HAND', 'PAYOUT_RECORDED', 'PAYOUT_REVERSED',
    'PAYOUT_ACCOUNT_OPENED', 'EURO_RATE_CHANGED'],
  review: ['REVIEW_APPROVED', 'REVIEW_REJECTED', 'REVIEW_REMOVED', 'REVIEW_REPORTS_KEPT', 'REVIEW_REPLY_APPROVED', 'REVIEW_REPLY_REJECTED',
    'REVIEW_REPLY_REMOVED', 'REVIEW_REPLY_REPORTS_KEPT', 'REVIEW_RESTORED', 'REVIEW_PUBLISHED_LATER', 'REVIEW_REPLY_PUBLISHED_LATER'],
  notification: ['EMAIL_SENT_AGAIN'],
};
const filters = ['action', 'actor', 'target', 'from', 'to'] as const;

/** What the team did, in one list from all parts of the site, or for one of them. Nobody can change it here. */
export function AuditPage() {
  const { t } = useTranslation();
  const [search, setSearch] = useSearchParams();
  const area = areas.find((one) => one === search.get('area'));
  const chosen = Object.fromEntries(filters.flatMap((name) => (search.get(name) ? [[name, search.get(name)!]] : [])));
  const log = useInfiniteQuery({
    queryKey: ['audit-log', area, chosen], initialPageParam: undefined as LogPart['after'],
    queryFn: ({ pageParam }) => readLog(area ? [area] : areas, chosen, pageParam),
    getNextPageParam: ({ after }) => after,
  });
  const missing = new Set(log.data?.pages.flatMap((part) => part.missing));
  const show = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const typed = [...new FormData(event.currentTarget)].map(([name, value]) => [name, String(value).trim()] as [string, string]);
    setSearch(typed.filter(([, value]) => value));
  };
  const field = (name: 'actor' | 'target' | 'from' | 'to', type: 'text' | 'date') => (
    <label className="block">
      <span className="mb-1 block">{t(`audit.${name}`)}</span>
      <input name={name} type={type} defaultValue={chosen[name]} className="input" autoComplete="off"
             {...(type === 'text' && { dir: 'ltr', spellCheck: false })}
             {...(name === 'actor' && { pattern: numberPattern, title: t('users.numberHint') })} />
    </label>
  );
  const options = (names: string[]) => names.map((action) => <option key={action} value={action}>{t(`audit.action.${action}`)}</option>);
  return (
    <>
      <h1 className="mb-4 text-4xl">{t('nav.admin/audit')}</h1>
      <p className="mb-6 max-w-prose">{t('audit.hint')}</p>
      <nav aria-label={t('areas.label')} className="mb-6 flex flex-wrap gap-x-6">
        <Link to="?" aria-current={area ? undefined : 'true'} className="choice">{t('areas.all')}</Link>
        {areas.map((value) => (
          <Link key={value} to={`?area=${value}`} aria-current={value === area ? 'true' : undefined} className="choice">{t(`areas.${value}`)}</Link>
        ))}
      </nav>
      <form key={search.toString()} onSubmit={show} className="mb-10 grid items-end gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {area && <input type="hidden" name="area" value={area} />}
        <label className="block">
          <span className="mb-1 block">{t('audit.actionLabel')}</span>
          <select name="action" defaultValue={chosen.action ?? ''} className="input">
            <option value="">{t('audit.all')}</option>
            {area ? options(actions[area]) : areas.map((one) => <optgroup key={one} label={t(`areas.${one}`)}>{options(actions[one])}</optgroup>)}
            {options(failures)}
          </select>
        </label>
        {field('actor', 'text')}
        {field('target', 'text')}
        {field('from', 'date')}
        {field('to', 'date')}
        <button className="button justify-self-start">{t('audit.show')}</button>
      </form>
      {missing.size > 0 && (
        <div className="mb-6"><Notice onRetry={() => void log.refetch()}>{t('audit.missing', { areas: [...missing].map((one) => t(`areas.${one}`)).join(' · ') })}</Notice></div>
      )}
      <Loaded query={log}>
        {({ pages }) => (pages[0]!.entries.length === 0 ? <Notice>{t('audit.empty')}</Notice> : (
          <>
            <ul className="divide-y divide-line border-y border-line">
              {pages.flatMap(({ entries }) => entries).map((entry) => <li key={entry.id} className="py-4"><Entry entry={entry} named={!area} /></li>)}
            </ul>
            {log.hasNextPage && <button type="button" className="button-quiet mt-6" disabled={log.isFetchingNextPage} onClick={() => void log.fetchNextPage()}>{t('audit.older')}</button>}
            {log.isFetchNextPageError && <div className="mt-4"><Failure error={log.error} /></div>}
          </>
        ))}
      </Loaded>
    </>
  );
}

function Entry({ entry, named }: { entry: LogEntry; named: boolean }) {
  const { t, i18n } = useTranslation();
  const language = useLanguage();
  const known = `audit.action.${entry.action}`;
  return (
    <article className="space-y-1">
      <h2 className="text-lg">{i18n.exists(known) ? t(known) : <bdi>{entry.action}</bdi>}</h2>
      {entry.detail && <p className="whitespace-pre-line break-words" dir="auto">{entry.detail}</p>}
      <p className="text-muted">{formatDateTime(entry.occurredAt, language)}{named && ` · ${t(`areas.${entry.area}`)}`}</p>
      <p className="break-words text-sm">{t('audit.actor')}: {entry.actorId
        ? <Link className="inline-block py-1 text-sea underline" to={`/${language}/admin/users?id=${entry.actorId}`}><bdi>{entry.actorId}</bdi></Link>
        : t('audit.system')}</p>
      <p className="break-words text-sm">{t('audit.target')}: {entry.targetType === 'User'
        ? <Link className="inline-block py-1 text-sea underline" to={`/${language}/admin/users?id=${entry.targetId}`}><bdi>{entry.targetId}</bdi></Link>
        : <bdi>{entry.targetType} {entry.targetId}</bdi>}</p>
    </article>
  );
}

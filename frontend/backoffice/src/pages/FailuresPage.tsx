import { useMutation, useQueries, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { FailedEmail, FailedEvent, Page } from '@shared/api/types';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { areas } from '../lib/areas';
import { useList } from '../lib/useList';

const emails = '/admin/failed-emails';
const queues = [{ name: 'emails', path: emails }, ...areas.map((area) => ({ name: area, path: `/admin/failed-events/${area}-service` }))];

/** Emails that did not leave, and messages between the parts of the site that one part could not handle. */
export function FailuresPage() {
  const { t } = useTranslation();
  const [search] = useSearchParams();
  const current = queues.find(({ name }) => name === search.get('area')) ?? queues[0]!;
  const counts = useQueries({
    queries: queues.map(({ path }) => ({ queryKey: [path, 'count'], queryFn: () => api<Page<unknown>>(`${path}?page=0&size=1`) })),
  });
  const count = (index: number) => counts[index]!.data?.totalElements ?? (counts[index]!.isError ? '?' : '…');
  return (
    <>
      <h1 className="mb-4 text-4xl">{t('nav.admin/failures')}</h1>
      <p className="mb-6 max-w-prose">{t('failures.hint')}</p>
      <nav aria-label={t('areas.label')} className="mb-6 flex flex-wrap gap-x-6">
        {queues.map(({ name }, index) => (
          <Link key={name} to={`?area=${name}`} aria-current={name === current.name ? 'true' : undefined} className="choice">
            {t(`areas.${name}`)} ({count(index)})
          </Link>
        ))}
      </nav>
      {current.path === emails ? <Emails /> : <Events key={current.path} path={current.path} />}
    </>
  );
}

function Emails() {
  const { t } = useTranslation();
  const query = useList<FailedEmail>(emails);
  return <List query={query} empty={t('failures.noEmails')}>{(email) => <Email email={email} />}</List>;
}

function Email({ email }: { email: FailedEmail }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const send = useMutation({
    mutationFn: () => api(`${emails}/${email.id}/send-again`, { method: 'POST' }),
    onSettled: () => queries.invalidateQueries({ queryKey: [emails] }),
  });
  return (
    <article className="space-y-2">
      <h2 className="text-lg"><bdi>{email.type}</bdi></h2>
      <p className="text-muted">{formatDateTime(email.createdAt, language)} · {t('failures.attempts', { number: email.attempts })}</p>
      {email.reason && <p className="break-words" dir="ltr">{email.reason}</p>}
      <p className="break-words text-sm">{t('failures.recipient')}: <Link className="inline-block py-1 text-sea underline" to={`/${language}/admin/users?id=${email.recipientId}`}><bdi>{email.recipientId}</bdi></Link></p>
      <button type="button" className="button" disabled={send.isPending} onClick={() => send.mutate()}>{t('failures.sendAgain')}</button>
      <Failure error={send.error} />
    </article>
  );
}

function Events({ path }: { path: string }) {
  const { t } = useTranslation();
  const query = useList<FailedEvent>(path);
  return <List query={query} empty={t('failures.noEvents')}>{(event) => <Event event={event} path={path} />}</List>;
}

function Event({ event, path }: { event: FailedEvent; path: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const act = useMutation({
    mutationFn: (reason: string | null) => api(`${path}/${event.id}/${reason === null ? 'retry' : 'give-up'}`,
      { method: 'POST', ...(reason === null ? {} : { body: JSON.stringify({ reason }) }) }),
    onSettled: () => queries.invalidateQueries({ queryKey: [path] }),
  });
  return (
    <article className="space-y-2">
      <h2 className="text-lg"><bdi>{event.topic}</bdi></h2>
      <p className="text-muted">{formatDateTime(event.failedAt, language)} · {t('failures.attempts', { number: event.attempts })}</p>
      <p className="break-words" dir="ltr">{event.error}</p>
      <details>
        <summary className="min-h-11 cursor-pointer content-center text-sea underline">{t('failures.content')}</summary>
        <pre dir="ltr" className="max-h-80 overflow-y-auto whitespace-pre-wrap break-all rounded-md bg-white p-3 text-sm" tabIndex={0}>{event.payload}</pre>
      </details>
      <div className="flex flex-wrap gap-3">
        <ConfirmDialog action={t('failures.retry')} question={t('failures.retryHint')} disabled={act.isPending} onConfirm={() => act.mutate(null)} />
        <ReasonDialog action={t('failures.giveUp')} hint={t('staff.reasonLogged')} warning={t('failures.giveUpWarning')} maxLength={500}
                      disabled={act.isPending} onConfirm={(reason) => act.mutate(reason)} />
      </div>
      <Failure error={act.error} />
    </article>
  );
}

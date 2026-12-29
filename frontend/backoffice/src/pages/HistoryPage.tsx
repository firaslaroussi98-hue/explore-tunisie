import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import type { RecordVersion } from '@shared/api/types';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { numberPattern } from '../lib/areas';
import { useList } from '../lib/useList';

/** The tables whose every change is kept. Messages are copies of what the other parts know, so they have no history. */
const tables = {
  identity: ['user_profile', 'provider_profile', 'provider_application', 'provider_document', 'account_block'],
  catalog: ['category', 'region', 'destination', 'activity', 'activity_revision', 'activity_photo', 'destination_photo'],
  booking: ['activity_schedule', 'booking', 'booking_cancellation'],
  payment: ['payment', 'payment_attempt', 'refund', 'payout_account'],
  review: ['review', 'review_report'],
};
type Area = keyof typeof tables;
const areas = Object.keys(tables) as Area[];
const filters = ['table', 'record', 'actor', 'from', 'to'] as const;

/** What a record said before each change, written by the database itself. Names, phones and texts of people are not kept here. */
export function HistoryPage() {
  const { t } = useTranslation();
  const [search, setSearch] = useSearchParams();
  const area = areas.find((value) => value === search.get('area')) ?? 'identity';
  const chosen = Object.fromEntries(filters.flatMap((name) => (search.get(name) ? [[name, search.get(name)!]] : [])));
  const query = useList<RecordVersion>(`/admin/history/${area}-service`, chosen);
  const show = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const typed = [...new FormData(event.currentTarget)].map(([name, value]) => [name, String(value).trim()] as [string, string]);
    setSearch(typed.filter(([, value]) => value));
  };
  const field = (name: 'record' | 'actor' | 'from' | 'to', label: string, type: 'text' | 'date') => (
    <label className="block">
      <span className="mb-1 block">{label}</span>
      <input name={name} type={type} defaultValue={chosen[name]} className="input" autoComplete="off"
             {...(type === 'text' && { dir: 'ltr', spellCheck: false, pattern: numberPattern, title: t('users.numberHint') })} />
    </label>
  );
  return (
    <>
      <h1 className="mb-4 text-4xl">{t('nav.super/history')}</h1>
      <p className="mb-6 max-w-prose">{t('history.hint')}</p>
      <nav aria-label={t('areas.label')} className="mb-6 flex flex-wrap gap-x-6">
        {areas.map((value) => (
          <Link key={value} to={`?area=${value}`} aria-current={value === area ? 'true' : undefined} className="choice">{t(`areas.${value}`)}</Link>
        ))}
      </nav>
      <form key={search.toString()} onSubmit={show} className="mb-10 grid items-end gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <input type="hidden" name="area" value={area} />
        <label className="block">
          <span className="mb-1 block">{t('history.kind')}</span>
          <select name="table" defaultValue={chosen.table ?? ''} className="input">
            <option value="">{t('audit.all')}</option>
            {tables[area].map((table) => <option key={table} value={table}>{t(`history.table.${table}`)}</option>)}
          </select>
        </label>
        {field('record', t('history.record'), 'text')}
        {field('actor', t('audit.actor'), 'text')}
        {field('from', t('audit.from'), 'date')}
        {field('to', t('audit.to'), 'date')}
        <button className="button justify-self-start">{t('audit.show')}</button>
      </form>
      <List query={query} empty={t('history.empty')} keyOf={({ table, recordId, validTo }) => `${table} ${recordId} ${validTo}`}>
        {(version) => <Version version={version} area={area} />}
      </List>
    </>
  );
}

function Version({ version, area }: { version: RecordVersion; area: Area }) {
  const { t, i18n } = useTranslation();
  const language = useLanguage();
  const kind = `history.table.${version.table}`;
  const text = (value: unknown) => (value === null ? t('history.nothing') : typeof value === 'string' ? value : JSON.stringify(value));
  const values = (names: string[]) => (
    <dl className="space-y-1 text-sm">
      {names.map((name) => (
        <div key={name} className="break-words">
          <dt className="inline"><bdi className="font-mono">{name}</bdi>:{' '}</dt>
          <dd className="inline"><bdi>{name in version.data ? text(version.data[name]) : t('history.personal')}</bdi></dd>
        </div>
      ))}
    </dl>
  );
  return (
    <article className="space-y-2">
      <h2 className="text-lg">{i18n.exists(kind) ? t(kind) : <bdi>{version.table}</bdi>}: {t(version.operation === 'DELETE' ? 'history.removed' : 'history.changed')}</h2>
      <p className="text-muted">
        {formatDateTime(version.validTo, language)}
        {version.validFrom && ` · ${t('history.since', { date: formatDateTime(version.validFrom, language) })}`}
      </p>
      <p className="break-words text-sm">{t('audit.actor')}: {version.changedBy
        ? <Link className="inline-block py-1 text-sea underline" to={`/${language}/admin/users?id=${version.changedBy}`}><bdi>{version.changedBy}</bdi></Link>
        : t('audit.system')}</p>
      <p className="break-words text-sm">{t('history.record')}: <Link className="inline-block py-1 text-sea underline" to={`?area=${area}&table=${version.table}&record=${encodeURIComponent(version.recordId)}`}><bdi>{version.recordId}</bdi></Link></p>
      {version.operation !== 'DELETE' && <div><h3 className="font-medium">{t('history.before')}</h3>{values(version.changed)}</div>}
      <details>
        <summary className="inline-flex min-h-11 cursor-pointer items-center text-sea underline underline-offset-4">{t('history.whole')}</summary>
        {values(Object.keys(version.data))}
      </details>
    </article>
  );
}

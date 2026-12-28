import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { FormEvent, ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { ArchivedAccount, ArchivedChoice, ArchivedReview } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { Notice } from '@shared/components/Notice';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { formatDate, formatDateTime } from '@shared/format';
import { nameOf } from '@shared/names';
import { useLanguage } from '@shared/useLanguage';
import { List } from '../components/List';
import { Loaded } from '../components/Loaded';
import { useList } from '../lib/useList';

const kinds = ['accounts', 'reviews', 'categories', 'regions', 'destinations'] as const;
type Kind = (typeof kinds)[number];

/** What has ended. A super administrator removes the end, with a reason, and it counts again. */
export function ArchivePage() {
  const { t } = useTranslation();
  const [search] = useSearchParams();
  const kind = kinds.find((value) => value === search.get('kind')) ?? 'accounts';
  return (
    <div className="max-w-3xl">
      <h1 className="mb-4 text-4xl">{t('nav.super/archive')}</h1>
      <p className="mb-6 max-w-prose">{t('archive.hint')}</p>
      <nav aria-label={t('archive.kinds')} className="mb-6 flex flex-wrap gap-x-6">
        {kinds.map((value) => (
          <Link key={value} to={`?kind=${value}`} aria-current={value === kind ? 'true' : undefined} className="choice">{t(`archive.kind.${value}`)}</Link>
        ))}
      </nav>
      {kind === 'accounts' ? <Accounts /> : kind === 'reviews' ? <Reviews /> : <Choices key={kind} kind={kind} />}
    </div>
  );
}

function Accounts() {
  const { t } = useTranslation();
  const query = useList<ArchivedAccount>('/admin/archive/accounts');
  // The address that was typed stays out of the address of the page.
  const find = useMutation({
    mutationFn: (email: string) => api<ArchivedAccount>('/admin/archive/accounts/find', { method: 'POST', body: JSON.stringify({ email }) }),
  });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    find.mutate(String(new FormData(event.currentTarget).get('email')).trim());
  };
  return (
    <>
      <form onSubmit={submit} className="mb-8 flex flex-wrap items-end gap-3">
        <label className="grow basis-72"><span className="mb-1 block">{t('archive.email')}</span>
          <input name="email" type="email" required maxLength={254} dir="ltr" autoComplete="off" spellCheck={false} className="input" />
        </label>
        <button className="button" disabled={find.isPending}>{t('support.find')}</button>
      </form>
      <Failure error={find.error} />
      {find.data
        ? (
          <>
            <Account account={find.data} onRestored={find.reset} />
            <button type="button" className="button-quiet mt-6" onClick={find.reset}>{t('archive.showAll')}</button>
          </>
        )
        : <List query={query} empty={t('archive.empty')}>{(account) => <Account account={account} />}</List>}
    </>
  );
}

function Account({ account, onRestored }: { account: ArchivedAccount; onRestored?: () => void }) {
  const { t } = useTranslation();
  const name = [account.firstName, account.lastName].filter(Boolean).join(' ');
  return (
    <Item kind="accounts" area="identity" item={account} title={account.email ?? t('archive.erasedAccount')} onRestored={onRestored}>
      {name && <p><bdi>{name}</bdi></p>}
      <p className="break-all text-sm">{t('users.number')}: <bdi>{account.id}</bdi></p>
    </Item>
  );
}

function Reviews() {
  const { t } = useTranslation();
  const query = useList<ArchivedReview>('/admin/archive/reviews');
  return (
    <List query={query} empty={t('archive.empty')}>
      {(review) => (
        <Item kind="reviews" area="review" item={review} title={review.activityTitle ?? review.activityId}>
          <p>{t('reviews.rating', { rating: review.rating })} · {t(`archive.endedBy.${review.endedBy}`)}</p>
          {review.comment && <p className="whitespace-pre-line break-words" dir="auto">{review.comment}</p>}
          {review.reply && <p className="whitespace-pre-line break-words border-s-4 border-line ps-4" dir="auto">{review.reply}</p>}
        </Item>
      )}
    </List>
  );
}

function Choices({ kind }: { kind: 'categories' | 'regions' | 'destinations' }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const path = `/admin/archive/${kind}`;
  const query = useQuery({ queryKey: [path], queryFn: () => api<ArchivedChoice[]>(path) });
  return (
    <Loaded query={query}>
      {(items) => (items.length === 0 ? <Notice>{t('archive.empty')}</Notice> : (
        <ul className="divide-y divide-line border-y border-line">
          {items.map((item) => (
            <li key={item.id} className="py-4">
              <Item kind={kind} area="catalog" item={item} title={nameOf(item, language)}><p className="text-sm text-muted"><bdi>{item.address}</bdi></p></Item>
            </li>
          ))}
        </ul>
      ))}
    </Loaded>
  );
}

interface ItemProps {
  kind: Kind;
  /** Where its history is. */
  area: 'identity' | 'review' | 'catalog';
  item: { id: string; validTo: string; restorableUntil?: string; erasedAt?: string };
  title: string;
  onRestored?: (() => void) | undefined;
  children: ReactNode;
}

function Item({ kind, area, item, title, onRestored, children }: ItemProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const path = `/admin/archive/${kind}`;
  const restore = useMutation({
    mutationFn: (reason: string) => api(`${path}/${item.id}/restore`, { method: 'POST', body: JSON.stringify({ reason }) }),
    onSuccess: onRestored,
    onSettled: () => Promise.all([path, `/admin/${kind}`, `/${kind}`].map((key) => queries.invalidateQueries({ queryKey: [key] }))),
  });
  return (
    <article className="space-y-2">
      <h2 className="break-words text-lg"><bdi>{title}</bdi></h2>
      {children}
      <p className="text-muted">
        {t('archive.ended', { date: item.restorableUntil ? formatDateTime(item.validTo, language) : formatDate(item.validTo, language) })}
        {item.erasedAt
          ? ` · ${t('archive.erased', { date: formatDate(item.erasedAt, language) })}`
          : item.restorableUntil && ` · ${t('archive.until', { date: formatDate(item.restorableUntil, language) })}`}
      </p>
      <div className="flex flex-wrap items-center gap-x-6 gap-y-2">
        {!item.erasedAt && (
          <ReasonDialog action={t('archive.restore')} hint={t('users.reason')} warning={t(`archive.effect.${kind}`)} maxLength={500} disabled={restore.isPending}
                        onConfirm={(reason) => restore.mutate(reason)} />
        )}
        <Link className="inline-flex min-h-11 items-center text-sea underline underline-offset-4" to={`/${language}/super/history?area=${area}&record=${item.id}`}>{t('archive.history')}</Link>
      </div>
      <Failure error={restore.error} />
    </article>
  );
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { Account } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { formatDate } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from '../components/Loaded';
import { Status } from '../components/Status';
import { isNumber } from '../lib/areas';

/** One account, found by its whole address or its number. The address of the page only contains the number. */
export function UsersPage() {
  const { t } = useTranslation();
  const [search, setSearch] = useSearchParams();
  const id = search.get('id') ?? '';
  const find = useMutation({
    mutationFn: async (typed: string) => (isNumber(typed) ? { id: typed }
      : api<{ id: string }>('/admin/users/find', { method: 'POST', body: JSON.stringify({ email: typed }) })),
    onSuccess: (found) => setSearch({ id: found.id }),
  });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSearch({});
    find.mutate(String(new FormData(event.currentTarget).get('who')).trim());
  };
  return (
    <div className="max-w-3xl">
      <h1 className="mb-6 text-4xl">{t('nav.admin/users')}</h1>
      <form onSubmit={submit} className="mb-10 flex flex-wrap items-end gap-3">
        <label className="grow basis-72"><span className="mb-1 block">{t('users.who')}</span>
          <input name="who" required maxLength={254} dir="ltr" autoComplete="off" spellCheck={false} aria-describedby="who-hint" className="input" />
        </label>
        <button className="button" disabled={find.isPending}>{t('support.find')}</button>
        <p id="who-hint" className="w-full text-sm text-muted">{t('users.hint')}</p>
      </form>
      <Failure error={find.error} />
      {id && <Found key={id} id={id} />}
    </div>
  );
}

function Found({ id }: { id: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const path = `/admin/users/${encodeURIComponent(id)}`;
  const query = useQuery({
    queryKey: [path], queryFn: () => api<Account>(path),
    refetchInterval: ({ state }) => (state.data?.changing ? 3000 : false),
  });
  const act = useMutation({
    mutationFn: ({ action, reason }: { action: 'block' | 'unblock'; reason: string }) =>
      api<Account>(`${path}/${action}`, { method: 'POST', body: JSON.stringify({ reason }) }),
    onSuccess: (account) => queries.setQueryData([path], account),
    onError: () => queries.invalidateQueries({ queryKey: [path] }),
  });
  return (
    <Loaded query={query}>
      {(account) => (
        <div className="space-y-6">
          <h2 className="flex flex-wrap items-center gap-3 break-all text-2xl">
            <bdi>{account.email ?? account.id}</bdi> <Status of="account" value={account.closed ? 'CLOSED' : account.blocked ? 'BLOCKED' : 'ACTIVE'} />
          </h2>
          {account.changing && <p role="status" className="text-muted">{t('users.changing')}</p>}
          <dl className="grid gap-x-8 gap-y-4 sm:grid-cols-2">
            <div><dt className="text-muted">{t('users.number')}</dt><dd className="break-all font-medium"><bdi>{account.id}</bdi></dd></div>
            <div><dt className="text-muted">{t('users.emailVerified')}</dt><dd className="font-medium">{t(account.emailVerified ? 'common.yes' : 'common.no')}</dd></div>
            {account.createdAt && <div><dt className="text-muted">{t('users.created')}</dt><dd className="font-medium">{formatDate(account.createdAt, language)}</dd></div>}
            <div><dt className="text-muted">{t('users.roles')}</dt><dd className="font-medium">{account.roles.map((role) => t(`users.role.${role}`)).join(', ') || t('finance.none')}</dd></div>
            {account.provider && (
              <div><dt className="text-muted">{t('users.provider')}</dt>
                <dd className="font-medium"><bdi>{account.provider.businessName}</bdi> · {t(`users.providerStatus.${account.provider.status}`)}</dd></div>
            )}
            {account.partner && (
              <div><dt className="text-muted">{t('users.role.PARTNER')}</dt>
                <dd className="font-medium"><Link className="text-sea underline" to={`/${language}/staff/partners/${account.partner.id}`}><bdi>{account.partner.name}</bdi></Link>
                  {' '}<Status of="partner" value={account.partner.status} /></dd></div>
            )}
          </dl>
          {account.staff ? <p className="max-w-prose">{t('users.staff')}</p> : account.closed ? <p className="max-w-prose">{t('users.closed')}</p> : account.blocked
            ? <ReasonDialog action={t('users.unblock')} hint={t('users.reason')} maxLength={500} disabled={act.isPending}
                            onConfirm={(reason) => act.mutate({ action: 'unblock', reason })} />
            : <ReasonDialog action={t('users.block')} hint={t('users.reason')} warning={t('users.blockWarning')} maxLength={500} disabled={act.isPending}
                            onConfirm={(reason) => act.mutate({ action: 'block', reason })} />}
          <Failure error={act.error} />
          <p><Link className="text-sea underline" to={`/${language}/admin/audit?area=identity&target=${account.id}`}>{t('users.decisions')}</Link></p>
        </div>
      )}
    </Loaded>
  );
}

import { useMutation, useQuery } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { api } from '@shared/api/client';
import type { PayoutAccount } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from './Loaded';

/**
 * Where the earnings of a provider or a hotel are sent. Only the last digits come back, and a change needs a fresh login: who has the account gets the money.
 *
 * @param page to come back to after that login
 */
export function BankDetails({ path, page }: { path: string; page: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useQuery({ queryKey: [path], queryFn: () => api<PayoutAccount>(path) });
  // Forgotten as soon as the page is left: the number was in it.
  const save = useMutation({ gcTime: 0, mutationFn: (account: { holder: string; number: string }) => api(path, { method: 'PUT', body: JSON.stringify(account) }) });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = event.currentTarget;
    const typed = new FormData(form);
    save.mutate({ holder: String(typed.get('holder')).trim(), number: String(typed.get('number')).trim() }, { onSuccess: () => form.reset() });
  };
  return (
    <section className="mt-12 max-w-xl space-y-4">
      <h2 className="text-2xl">{t('bank.title')}</h2>
      <Loaded query={query}>
        {({ lastDigits, changedAt, freshLogin }) => (
          <>
            {lastDigits && changedAt
              ? <p>{t('bank.current')} <strong dir="ltr" className="font-semibold">•••• {lastDigits}</strong><br /><span className="text-sm text-muted">{t('bank.since', { date: formatDateTime(changedAt, language) })}</span></p>
              : <p className="border-s-4 border-sun ps-4">{t('bank.none')}</p>}
            <p className="text-muted">{t('bank.hint')}</p>
            {save.isSuccess && <p role="status">{t('common.saved')}</p>}
            {freshLogin ? (
              <form onSubmit={submit} className="space-y-4">
                <label className="block"><span className="mb-1 block">{t('bank.holder')}</span>
                  <input name="holder" required maxLength={100} dir="auto" autoComplete="off" className="input" />
                </label>
                <label className="block"><span className="mb-1 block">{t('bank.number')}</span>
                  <input name="number" required maxLength={50} dir="ltr" autoComplete="off" spellCheck={false} aria-describedby="bank-number" className="input" />
                  <span id="bank-number" className="text-sm text-muted">{t('bank.numberHint')}</span>
                </label>
                <button className="button" disabled={save.isPending}>{t(lastDigits ? 'bank.change' : 'common.save')}</button>
              </form>
            ) : (
              <>
                <p>{t('bank.signInAgain')}</p>
                <a className="button-quiet" href={`/login?action=login&returnTo=${encodeURIComponent(`/backoffice/${language}/${page}`)}`}>{t('bank.signIn')}</a>
              </>
            )}
            <Failure error={save.error} />
          </>
        )}
      </Loaded>
    </section>
  );
}

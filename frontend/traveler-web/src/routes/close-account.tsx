import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { PersonalPage } from '@/components/PersonalPage';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { api, csrfToken } from '@shared/api/client';
import type { Closure } from '@shared/api/types';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { Loading, Notice } from '@shared/components/Notice';
import { formatDate } from '@shared/format';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/close-account';

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return [
    ...pageMeta({ title: createI18n(language, '').t('close.title'), pathname: location.pathname, site: matches[0].loaderData }),
    { name: 'robots', content: 'noindex' },
  ];
}

export default function CloseAccount() {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const close = useMutation({
    mutationFn: async () => {
      const closed = await api<{ restorableUntil: string }>('/me/closure', { method: 'POST', body: JSON.stringify({ language }) });
      // The account is closed whatever happens now. The gateway answers with a redirect to the login server, which has already ended its own session.
      await fetch('/logout', { method: 'POST', headers: { 'X-XSRF-TOKEN': csrfToken() }, redirect: 'manual' }).catch(() => undefined);
      return closed;
    },
    // Nothing of this person stays in the memory of the page.
    onSuccess: () => { queries.removeQueries({ predicate: ({ queryKey }) => queryKey[0] !== 'session' }); void queries.invalidateQueries({ queryKey: ['session'] }); },
    onError: () => queries.invalidateQueries({ queryKey: ['/me/closure'] }),
  });
  if (close.data) {
    return (
      <div className="page space-y-6 py-10">
        <h1 className="text-4xl">{t('close.done')}</h1>
        <p role="status" className="max-w-2xl">{t('close.doneHint', { date: formatDate(close.data.restorableUntil, language) })}</p>
        <Link className="button" to={`/${language}`}>{t('common.home')}</Link>
      </div>
    );
  }
  return (
    <PersonalPage title={t('close.title')}>
      <Closing closing={close.isPending} error={close.error} onClose={() => close.mutate()} />
      <p className="mt-10"><Link className="inline-flex min-h-11 items-center text-sea underline underline-offset-4" to={`/${language}/account`}>{t('close.back')}</Link></p>
    </PersonalPage>
  );
}

/** What the traveler settles on the page of the bookings. */
const travels = ['UPCOMING_BOOKING', 'WAITING_FOR_PAYMENT', 'OPEN_REFUND'];

function Closing({ closing, error, onClose }: { closing: boolean; error: unknown; onClose: () => void }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useQuery({ queryKey: ['/me/closure'], queryFn: () => api<Closure>('/me/closure'), retry: 1 });
  if (query.isPending) return <Loading />;
  if (!query.data) return <Notice onRetry={() => void query.refetch()}>{t('close.unavailable')}</Notice>;
  const { obstacles, freshLogin, restorableUntil } = query.data;
  if (obstacles.length > 0) {
    return (
      <div className="max-w-2xl space-y-6">
        <p className="font-medium">{t('close.notNow')}</p>
        <ul className="list-disc space-y-2 ps-6">{obstacles.map((obstacle) => <li key={obstacle}>{t(`close.obstacle.${obstacle}`)}</li>)}</ul>
        {obstacles.some((obstacle) => obstacle.startsWith('PROVIDER')) && <a className="button" href={`/backoffice/${language}`}>{t('close.space')}</a>}
        {obstacles.some((obstacle) => travels.includes(obstacle)) && <Link className="button" to={`/${language}/bookings`}>{t('nav.bookings')}</Link>}
        <p>{t('close.help')} <Link className="text-sea underline underline-offset-4" to={`/${language}/contact`}>{t('contact.title')}</Link></p>
        <Failure error={error} />
      </div>
    );
  }
  return (
    <div className="max-w-2xl space-y-6">
      <ul className="list-disc space-y-3 ps-6">
        {['login', 'reviews', 'provider', 'business'].map((point) => <li key={point}>{t(`close.effect.${point}`)}</li>)}
        <li>{t('close.effect.restore', { date: formatDate(restorableUntil, language) })}</li>
        {['erased', 'kept'].map((point) => <li key={point}>{t(`close.effect.${point}`)}</li>)}
      </ul>
      {freshLogin
        ? <ConfirmDialog action={t('close.confirm')} question={t('close.question', { date: formatDate(restorableUntil, language) })} disabled={closing} onConfirm={onClose} />
        : (
          <>
            <p>{t('close.signInAgain')}</p>
            <a className="button" href={`/login?action=login&returnTo=${encodeURIComponent(`/${language}/account/close`)}`}>{t('close.signIn')}</a>
          </>
        )}
      <Failure error={error} />
    </div>
  );
}

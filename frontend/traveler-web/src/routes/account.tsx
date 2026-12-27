import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { PersonalPage } from '@/components/PersonalPage';
import { createI18n } from '@/i18n';
import { pageMeta } from '@/lib/pageMeta';
import { api } from '@shared/api/client';
import type { Profile } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { Loading, Notice } from '@shared/components/Notice';
import { defaultLanguage, isLanguage, languageNames, languages } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/account';

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return [
    ...pageMeta({ title: createI18n(language, '').t('account.title'), pathname: location.pathname, site: matches[0].loaderData }),
    { name: 'robots', content: 'noindex' },
  ];
}

export default function Account() {
  const { t } = useTranslation();
  return <PersonalPage title={t('account.title')}><Details /></PersonalPage>;
}

function Details() {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  // Somebody who only traveled so far has no profile yet: this makes it, or answers with the one that is there.
  const query = useQuery({ queryKey: ['/me'], queryFn: () => api<Profile>('/users/register', { method: 'POST', body: '{}' }), retry: 1, refetchOnWindowFocus: false });
  const save = useMutation({
    mutationFn: (changes: Record<string, string>) => api<Profile>('/me', { method: 'PATCH', body: JSON.stringify(changes) }),
    onSuccess: (profile) => queries.setQueryData(['/me'], profile),
  });
  if (query.isPending) return <Loading />;
  if (!query.data) return <Notice onRetry={() => void query.refetch()}>{t('error.unavailable')}</Notice>;
  const profile = query.data;
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    save.mutate(Object.fromEntries([...new FormData(event.currentTarget)].map(([name, value]) => [name, String(value).trim()])));
  };
  // The login server asks for them on its own pages, so that this site never sees a password.
  const change = (action: 'password' | 'email') => `/login?action=${action}&returnTo=${encodeURIComponent(`/${language}/account`)}`;
  const field = (name: 'firstName' | 'lastName', autoComplete: string) => (
    <label className="block">
      <span className="mb-1 block font-medium">{t(`account.${name}`)}</span>
      <input name={name} defaultValue={profile[name] ?? ''} required maxLength={100} dir="auto" autoComplete={autoComplete} className="input" />
    </label>
  );
  return (
    <div className="max-w-2xl space-y-12">
      <form onSubmit={submit} className="space-y-5">
        <div className="grid gap-5 sm:grid-cols-2">{field('firstName', 'given-name')}{field('lastName', 'family-name')}</div>
        <label className="block">
          <span className="mb-1 block font-medium">{t('account.language')}</span>
          <select name="language" defaultValue={profile.language ?? language.toUpperCase()} className="input" aria-describedby="language-hint">
            {languages.map((one) => <option key={one} value={one.toUpperCase()} lang={one}>{languageNames[one]}</option>)}
          </select>
          <span id="language-hint" className="mt-1 block text-sm text-muted">{t('account.languageHint')}</span>
        </label>
        <button className="button" disabled={save.isPending}>{t('account.save')}</button>
        {save.isSuccess && <p role="status">{t('account.saved')}</p>}
        <Failure error={save.error} />
      </form>
      <section className="space-y-4">
        <h2 className="text-2xl">{t('account.login')}</h2>
        <p>{t('account.email')}: <bdi className="break-all font-medium">{profile.email}</bdi></p>
        <p>{t('account.loginHint')}</p>
        <div className="flex flex-wrap gap-3">
          <a className="button-quiet" href={change('email')}>{t('account.changeEmail')}</a>
          <a className="button-quiet" href={change('password')}>{t('account.changePassword')}</a>
        </div>
      </section>
      <section className="space-y-4 border-t border-line pt-8">
        <h2 className="text-2xl">{t('close.title')}</h2>
        <p>{t('close.intro')}</p>
        <Link className="button-quiet" to={`/${language}/account/close`}>{t('close.open')}</Link>
      </section>
    </div>
  );
}

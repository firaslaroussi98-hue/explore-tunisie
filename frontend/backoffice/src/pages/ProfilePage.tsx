import { useMutation, useQuery } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { api } from '@shared/api/client';
import type { ProviderProfile } from '@shared/api/types';
import { useLanguage } from '@shared/useLanguage';
import { BusinessFields } from '../components/BusinessFields';
import { Failure } from '@shared/components/Failure';
import { Loaded } from '../components/Loaded';

const path = '/provider/profile';

export function ProfilePage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useQuery({ queryKey: [path], queryFn: () => api<ProviderProfile>(path) });
  const save = useMutation({
    mutationFn: (form: FormData) => api(path, { method: 'PATCH', body: JSON.stringify(Object.fromEntries(form)) }),
  });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    save.mutate(new FormData(event.currentTarget));
  };
  return (
    <div className="max-w-2xl">
      <h1 className="mb-6 text-4xl">{t('nav.profile')}</h1>
      <Loaded query={query}>
        {(provider) => (
          <form onSubmit={submit} className="space-y-5">
            <p><a className="text-sea underline" href={`/${language}/providers/${provider.id}`}>{t('profile.public')}</a></p>
            {provider.proposedName && <p role="status" className="border-s-4 border-sun ps-4">{t('profile.nameWaits', { name: provider.businessName })}</p>}
            {provider.nameRefusalReason && (
              <div className="border-s-4 border-sun ps-4">
                <p className="font-medium">{t('profile.nameRefused', { name: provider.businessName })}</p>
                <p className="mt-1 whitespace-pre-line" dir="auto">{provider.nameRefusalReason}</p>
              </div>
            )}
            <BusinessFields provider={{ ...provider, businessName: provider.proposedName ?? provider.businessName }} registration={false} />
            <p className="text-sm text-muted">{t('profile.nameHint')}</p>
            <p className="text-muted">{t('business.registrationNumber')}: <bdi>{provider.registrationNumber}</bdi></p>
            <button className="button" disabled={save.isPending}>{t('common.save')}</button>
            {save.isSuccess && <p role="status" className="text-muted">{t('common.saved')}</p>}
            <Failure error={save.error} />
          </form>
        )}
      </Loaded>
      <section className="mt-12 space-y-4 border-t border-line pt-8">
        <h2 className="text-2xl">{t('stays.title')}</h2>
        <p>{t(query.data?.staysAllowed ? 'stays.approved' : 'stays.intro')}</p>
        <Link className="button-quiet" to={`/${language}/stays`}>{t('stays.open')}</Link>
      </section>
      <section className="mt-12 space-y-4 border-t border-line pt-8">
        <h2 className="text-2xl">{t('profile.stop')}</h2>
        <p>{t('profile.stopHint')}</p>
        <a className="button-quiet" href={`/${language}/account/close`}>{t('profile.stopOpen')}</a>
      </section>
    </div>
  );
}

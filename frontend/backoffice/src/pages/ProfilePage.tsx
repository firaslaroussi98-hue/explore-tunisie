import { useMutation, useQuery } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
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
            <BusinessFields provider={provider} registration={false} />
            <p className="text-muted">{t('business.registrationNumber')}: <bdi>{provider.registrationNumber}</bdi></p>
            <button className="button" disabled={save.isPending}>{t('common.save')}</button>
            {save.isSuccess && <p role="status" className="text-muted">{t('common.saved')}</p>}
            <Failure error={save.error} />
          </form>
        )}
      </Loaded>
    </div>
  );
}

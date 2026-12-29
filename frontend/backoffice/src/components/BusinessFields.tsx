import type { InputHTMLAttributes } from 'react';
import { useTranslation } from 'react-i18next';
import type { ProviderProfile } from '@shared/api/types';

/** One line of the form of a business, with its label. */
export function Field({ name, ...input }: { name: string } & InputHTMLAttributes<HTMLInputElement>) {
  const { t } = useTranslation();
  return (
    <label className="block">
      <span className="mb-1 block">{t(`business.${name}`)}</span>
      <input name={name} required className="input" {...input} />
    </label>
  );
}

/** The limits are the ones of identity-service, which checks them again. */
export function BusinessFields({ provider, registration }: { provider: ProviderProfile | undefined; registration: boolean }) {
  const { t } = useTranslation();
  return (
    <>
      <Field name="businessName" defaultValue={provider?.businessName} maxLength={255} dir="auto" autoComplete="organization" />
      <Field name="contactEmail" defaultValue={provider?.contactEmail} type="email" maxLength={255} dir="ltr" autoComplete="email" />
      <Field name="phone" defaultValue={provider?.phone} type="tel" maxLength={20} dir="ltr" autoComplete="tel" />
      <Field name="address" defaultValue={provider?.address} maxLength={500} dir="auto" autoComplete="street-address" />
      {registration && <Field name="registrationNumber" defaultValue={provider?.registrationNumber} maxLength={40} dir="ltr" />}
      <label className="block">
        <span className="mb-1 block">{t('business.description')}</span>
        <textarea name="description" defaultValue={provider?.description} maxLength={4000} rows={5} dir="auto" className="input" />
        <span className="text-sm text-muted">{t('business.descriptionHint')}</span>
      </label>
    </>
  );
}

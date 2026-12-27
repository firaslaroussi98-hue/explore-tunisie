import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { createI18n } from '@/i18n';
import { owner } from '@/lib/owner.server';
import { pageMeta } from '@/lib/pageMeta';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/contact';

export const loader = () => ({ owner: owner() });

export function meta({ params, matches, location }: Route.MetaArgs) {
  const { t } = createI18n(isLanguage(params.lang) ? params.lang : defaultLanguage, '');
  return pageMeta({ title: t('contact.title'), description: t('contact.intro'), pathname: location.pathname, site: matches[0].loaderData });
}

/** How to reach a person, and who answers for the site. */
export default function Contact({ loaderData: { owner: { name, address, registration, email, phone } } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const link = 'text-sea underline underline-offset-4';
  const missing = <span className="text-muted">{t('contact.missing')}</span>;
  const publisher: [string, string | undefined][] = [
    [t('contact.name'), name], [t('contact.address'), address], [t('contact.registration'), registration],
  ];
  const line = (label: string, value: ReactNode) => <div key={label}><dt className="font-medium">{label}</dt><dd className="mt-1">{value}</dd></div>;
  return (
    <div className="page max-w-3xl py-12">
      <h1 className="display text-4xl sm:text-5xl">{t('contact.title')}</h1>
      <p className="mt-5 text-lg">{t('contact.intro')}</p>
      <dl className="mt-8 grid gap-6 sm:grid-cols-2">
        {line(t('contact.email'), email ? <a className={`${link} inline-flex min-h-11 items-center text-lg break-all`} dir="ltr" href={`mailto:${email}`}>{email}</a> : missing)}
        {phone && line(t('contact.phone'), <a className={`${link} inline-flex min-h-11 items-center text-lg`} dir="ltr" href={`tel:${phone.replace(/[^+\d]/g, '')}`}>{phone}</a>)}
      </dl>
      <p className="mt-6">{t('contact.booking')} <Link className={link} to={`/${language}/bookings`}>{t('nav.bookings')}</Link></p>
      <h2 className="mt-12 text-2xl">{t('contact.publisher')}</h2>
      <dl className="mt-4 space-y-4">
        {publisher.map(([label, value]) => line(label, value ? <bdi className="whitespace-pre-line">{value}</bdi> : missing))}
      </dl>
      <ul className="mt-10 flex flex-wrap gap-x-8">
        {(['terms', 'privacy'] as const).map((page) => <li key={page}><Link className={`${link} inline-flex min-h-11 items-center`} to={`/${language}/${page}`}>{t(`legal.${page}`)}</Link></li>)}
      </ul>
    </div>
  );
}

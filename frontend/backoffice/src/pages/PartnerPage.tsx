import { useMutation, useQuery } from '@tanstack/react-query';
import { useRef, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { api, ApiError } from '@shared/api/client';
import type { Partner, SavePartner } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { Notice } from '@shared/components/Notice';
import { SignOut } from '@shared/components/SignOut';
import { useLanguage } from '@shared/useLanguage';
import { useSession } from '@shared/useSession';
import { ApplicationReason } from '../components/ApplicationReason';
import { Field } from '../components/BusinessFields';
import { Loaded } from '../components/Loaded';
import { downloadQr, qrPath } from '../lib/qr';

const path = '/me/partner-application';

/** Null when this person never asked. */
async function load(): Promise<Partner | null> {
  try {
    return await api<Partner>(path);
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) return null;
    throw error;
  }
}

/** The whole life of a hotel that sends travelers: it asks, waits, gets its link, and may be refused or suspended. */
export function PartnerPage() {
  const { t } = useTranslation();
  const query = useQuery({ queryKey: [path], queryFn: load });
  return (
    <div className="max-w-2xl">
      <h1 className="mb-4 text-4xl">{t('partner.title')}</h1>
      <Loaded query={query}>{(partner) => <Hotel partner={partner} />}</Loaded>
    </div>
  );
}

function Hotel({ partner }: { partner: Partner | null }) {
  const { t } = useTranslation();
  switch (partner?.status) {
    case 'ACTIVE':
      return <Accepted partner={partner} />;
    case 'SUSPENDED':
      return <><ApplicationReason title={t('partner.suspended')} reason={partner.reason} /><p>{t('partner.suspendedHint')}</p></>;
    case 'SUBMITTED':
      return <><Notice>{t('partner.waiting')}</Notice><h2 className="mt-10 mb-5 text-2xl">{t('partner.correct')}</h2><Request partner={partner} /></>;
    case 'REFUSED':
      return <><ApplicationReason title={t('partner.refused')} reason={partner.reason} /><p className="mb-6">{t('partner.again')}</p><Request partner={partner} /></>;
    default:
      return <><p>{t('partner.intro')}</p><p className="mt-3 mb-8 text-muted">{t('partner.own')}</p><Request partner={null} /></>;
  }
}

const typed = (form: HTMLFormElement) => Object.fromEntries([...new FormData(form)].map(([name, value]) => [name, String(value).trim()]));

/** The limits are the ones of identity-service, which checks them again. */
function ContactFields({ partner }: { partner: Partner | null }) {
  return (
    <>
      <Field name="contactEmail" defaultValue={partner?.contactEmail} type="email" maxLength={255} dir="ltr" autoComplete="email" />
      <Field name="phone" defaultValue={partner?.phone} type="tel" maxLength={20} dir="ltr" autoComplete="tel" />
      <Field name="address" defaultValue={partner?.address} maxLength={500} dir="auto" autoComplete="street-address" />
    </>
  );
}

function Request({ partner }: { partner: Partner | null }) {
  const { t } = useTranslation();
  const send = useMutation({ mutationFn: (request: SavePartner) => api(path, { method: 'PUT', body: JSON.stringify(request) }) });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    send.mutate(typed(event.currentTarget) as SavePartner);
  };
  return (
    <form onSubmit={submit} className="space-y-5">
      <Field name="name" defaultValue={partner?.name} maxLength={255} dir="auto" autoComplete="organization" />
      <Field name="registrationNumber" defaultValue={partner?.registrationNumber} maxLength={40} dir="ltr" />
      <ContactFields partner={partner} />
      <button className="button" disabled={send.isPending}>{t(partner?.status === 'SUBMITTED' ? 'common.save' : 'partner.send')}</button>
      {send.isSuccess && <p role="status" className="text-muted">{t('common.saved')}</p>}
      <Failure error={send.error} />
    </form>
  );
}

function Accepted({ partner }: { partner: Partner }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const hasRole = useSession().data?.roles.includes('PARTNER');
  const save = useMutation({ mutationFn: (contact: object) => api('/partner/profile', { method: 'PATCH', body: JSON.stringify(contact) }) });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    save.mutate(typed(event.currentTarget));
  };
  // The login only learns of the decision the next time.
  if (!hasRole) return <><Notice>{t('partner.signInAgain')}</Notice><SignOut className="button mt-6">{t('nav.signOut')}</SignOut></>;
  return (
    <div className="space-y-12">
      <p className="text-2xl"><bdi>{partner.name}</bdi></p>
      {partner.code && <HotelLink code={partner.code} />}
      <form onSubmit={submit} className="space-y-5">
        <h2 className="text-2xl">{t('partner.contact')}</h2>
        <ContactFields partner={partner} />
        <p className="text-muted">{t('business.registrationNumber')}<br /><bdi>{partner.registrationNumber}</bdi><br />{t('partner.fixed')}</p>
        <button className="button" disabled={save.isPending}>{t('common.save')}</button>
        {save.isSuccess && <p role="status" className="text-muted">{t('common.saved')}</p>}
        <Failure error={save.error} />
      </form>
      <section className="space-y-4 border-t border-line pt-8">
        <h2 className="text-2xl">{t('partner.stop')}</h2>
        <p>{t('partner.stopHint')}</p>
        <a className="button-quiet" href={`/${language}/account/close`}>{t('partner.stopOpen')}</a>
      </section>
    </div>
  );
}

function HotelLink({ code }: { code: string }) {
  const { t } = useTranslation();
  const link = `${window.location.origin}/h/${code}`;
  const { size, path: squares } = qrPath(link);
  const field = useRef<HTMLInputElement>(null);
  const [copied, setCopied] = useState(false);
  const copy = async () => {
    field.current?.select();
    // Where the browser does not allow it, the text is selected and can be copied by hand.
    setCopied(await navigator.clipboard.writeText(link).then(() => true, () => false));
  };
  return (
    <>
      <section className="space-y-4">
        <h2 className="text-2xl">{t('partner.link')}</h2>
        <p>{t('partner.linkHint')}</p>
        <div className="flex flex-wrap gap-3">
          <input ref={field} readOnly value={link} dir="ltr" aria-label={t('partner.link')} className="input grow basis-60" />
          <button type="button" className="button" onClick={() => void copy()}>{t('partner.copy')}</button>
        </div>
        <p role="status" className="text-muted">{copied && t('partner.copied')}</p>
      </section>
      <section className="space-y-4">
        <h2 className="text-2xl">{t('partner.qr')}</h2>
        <p>{t('partner.qrHint')}</p>
        <svg role="img" aria-label={t('partner.qrAlt', { link })} viewBox={`0 0 ${size} ${size}`} shapeRendering="crispEdges" className="w-60 max-w-full bg-white">
          <path d={squares} fill="#000" />
        </svg>
        <button type="button" className="button-quiet" onClick={() => downloadQr(link, `explore-tunisia-${code}.png`)}>{t('partner.download')}</button>
      </section>
    </>
  );
}

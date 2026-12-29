import { useMutation, useQuery } from '@tanstack/react-query';
import { useRef, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { api } from '@shared/api/client';
import type { ProviderApplication, SaveApplication } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { SignOut } from '@shared/components/SignOut';
import { useLanguage } from '@shared/useLanguage';
import { useSession } from '@shared/useSession';
import { ApplicationReason } from '../components/ApplicationReason';
import { BusinessFields } from '../components/BusinessFields';
import { Documents } from '../components/Documents';
import { Failure } from '@shared/components/Failure';
import { Loaded } from '../components/Loaded';
import { loadPartner, partnerPath } from '../lib/partner';
import { businessPath as path, loadApplication, missingDocuments } from '../lib/application';

export function ApplicationPage() {
  const { t } = useTranslation();
  const query = useQuery({ queryKey: [path], queryFn: () => loadApplication(path) });
  return (
    <div className="max-w-2xl">
      <h1 className="mb-4 text-4xl">{t('application.title')}</h1>
      <Loaded query={query}>{(application) => <Application application={application} />}</Loaded>
    </div>
  );
}

/** Only when the site takes partners: the service refuses the question while it does not. */
function PartnerInvitation() {
  const { t } = useTranslation();
  const language = useLanguage();
  const open = useQuery({ queryKey: [partnerPath], queryFn: loadPartner }).isSuccess;
  return open && <p className="mb-8"><Link className="inline-flex min-h-11 items-center text-sea underline" to={`/${language}/partner`}>{t('partner.invite')}</Link></p>;
}

function Application({ application }: { application: ProviderApplication | null }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const [again, setAgain] = useState(false);
  const isProvider = useSession().data?.roles.includes('PROVIDER');

  if (!application) {
    return <><p className="mb-4 text-muted">{t('application.intro')}</p><PartnerInvitation /><Editor application={null} /></>;
  }
  if (application.provider.status === 'SUSPENDED') return <Notice>{t('application.suspended')}</Notice>;
  switch (application.status) {
    case 'SUBMITTED':
      return <Notice>{t('application.waiting')}</Notice>;
    case 'APPROVED':
      return isProvider
        ? <><Notice>{t('application.approved')}</Notice><Link className="button mt-6" to={`/${language}/activities`}>{t('nav.activities')}</Link></>
        : <><Notice>{t('application.approvedSignIn')}</Notice><SignOut className="button mt-6">{t('nav.signOut')}</SignOut></>;
    case 'REJECTED':
      return again ? <Editor application={application} startsAgain /> : (
        <>
          <ApplicationReason title={t('application.rejected')} reason={application.decisionReason} />
          <button type="button" className="button mt-6" onClick={() => setAgain(true)}>{t('application.again')}</button>
        </>
      );
    default:
      return (
        <>
          {application.status === 'CHANGES_REQUESTED' && <ApplicationReason title={t('application.changesRequested')} reason={application.decisionReason} />}
          <Editor application={application} />
        </>
      );
  }
}

function read(form: HTMLFormElement): SaveApplication {
  const data = new FormData(form);
  const text = (name: string) => String(data.get(name) ?? '').trim();
  return {
    businessName: text('businessName'), contactEmail: text('contactEmail'), phone: text('phone'),
    address: text('address'), registrationNumber: text('registrationNumber'), description: text('description'),
    offersSeaActivities: data.get('offersSeaActivities') === 'yes',
  };
}

/** The documents need a saved draft, so they appear after the first save. */
function Editor({ application, startsAgain = false }: { application: ProviderApplication | null; startsAgain?: boolean }) {
  const { t } = useTranslation();
  const form = useRef<HTMLFormElement>(null);
  const save = useMutation({
    mutationFn: (business: SaveApplication) => api(path, { method: 'PUT', body: JSON.stringify(business) }),
  });
  const send = useMutation({
    mutationFn: async (business: SaveApplication) => {
      await api(path, { method: 'PUT', body: JSON.stringify(business) });
      await api(`${path}/submit`, { method: 'POST' });
    },
  });
  const draft = startsAgain ? null : application;
  const missing = draft ? missingDocuments(draft) : [];
  const busy = save.isPending || send.isPending;

  const onSave = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    send.reset();
    save.mutate(read(event.currentTarget));
  };
  const onSend = () => {
    if (!form.current?.reportValidity()) return;
    save.reset();
    send.mutate(read(form.current));
  };

  return (
    <div className="space-y-10">
      <form ref={form} onSubmit={onSave} className="space-y-5">
        <h2 className="text-2xl">{t('application.business')}</h2>
        <BusinessFields provider={application?.provider} registration />
        <fieldset>
          <legend className="mb-1">{t('application.sea')}</legend>
          <div className="flex gap-8">
            {['yes', 'no'].map((answer) => (
              <label key={answer} className="flex min-h-11 items-center gap-2">
                <input type="radio" name="offersSeaActivities" value={answer} required className="size-5 accent-sea"
                       defaultChecked={application ? application.offersSeaActivities === (answer === 'yes') : undefined} />
                {t(`common.${answer}`)}
              </label>
            ))}
          </div>
        </fieldset>
        <button className={draft ? 'button-quiet' : 'button'} disabled={busy}>{draft ? t('common.save') : t('application.continue')}</button>
        {save.isSuccess && <p role="status" className="text-muted">{t('common.saved')}</p>}
        <Failure error={save.error} />
      </form>
      {draft && (
        <>
          <Documents application={draft} path={path} />
          <section className="space-y-4 border-t border-line pt-8">
            <h2 className="text-2xl">{t('application.send')}</h2>
            {missing.length > 0
              ? <p>{t('application.missing', { documents: missing.map((type) => t(`documents.${type}`)).join(' · ') })}</p>
              : <p>{t('application.ready')}</p>}
            <button type="button" className="button" disabled={busy || missing.length > 0} onClick={onSend}>{t('application.send')}</button>
            <Failure error={send.error} />
          </section>
        </>
      )}
    </div>
  );
}

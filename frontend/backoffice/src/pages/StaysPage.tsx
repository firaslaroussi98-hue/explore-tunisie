import { useMutation, useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { api } from '@shared/api/client';
import type { ProviderApplication } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { Notice } from '@shared/components/Notice';
import { useLanguage } from '@shared/useLanguage';
import { ApplicationReason } from '../components/ApplicationReason';
import { Documents } from '../components/Documents';
import { Loaded } from '../components/Loaded';
import { loadApplication, missingDocuments, staysPath } from '../lib/application';

/** A provider sends the licence for trips with nights. Nobody can sell one before the team has checked it. */
export function StaysPage() {
  const { t } = useTranslation();
  const query = useQuery({ queryKey: [staysPath], queryFn: () => loadApplication(staysPath) });
  return (
    <div className="max-w-2xl">
      <h1 className="mb-4 text-4xl">{t('stays.title')}</h1>
      <Loaded query={query}>{(application) => <Stays application={application} />}</Loaded>
    </div>
  );
}

function Stays({ application }: { application: ProviderApplication | null }) {
  const { t } = useTranslation();
  const language = useLanguage();
  switch (application?.status) {
    case undefined:
      return <><p className="mb-6 text-muted">{t('stays.intro')}</p><Start label={t('stays.start')} /></>;
    case 'SUBMITTED':
      return <Notice>{t('application.waiting')}</Notice>;
    case 'APPROVED':
      return <><Notice>{t('stays.approved')}</Notice><Link className="button mt-6" to={`/${language}/activities`}>{t('nav.activities')}</Link></>;
    case 'REJECTED':
      return <><ApplicationReason title={t('stays.rejected')} reason={application?.decisionReason} /><Start label={t('application.again')} /></>;
    default:
      return application && <Draft application={application} />;
  }
}

function Start({ label }: { label: string }) {
  const start = useMutation({ mutationFn: () => api(staysPath, { method: 'PUT' }) });
  return (
    <>
      <button type="button" className="button" disabled={start.isPending} onClick={() => start.mutate()}>{label}</button>
      <Failure error={start.error} />
    </>
  );
}

function Draft({ application }: { application: ProviderApplication }) {
  const { t } = useTranslation();
  const send = useMutation({ mutationFn: () => api(`${staysPath}/submit`, { method: 'POST' }) });
  const missing = missingDocuments(application);
  return (
    <div className="space-y-10">
      {application.status === 'CHANGES_REQUESTED'
        ? <ApplicationReason title={t('application.changesRequested')} reason={application.decisionReason} />
        : <p className="text-muted">{t('stays.intro')}</p>}
      <Documents application={application} path={staysPath} />
      <section className="space-y-4 border-t border-line pt-8">
        <h2 className="text-2xl">{t('application.send')}</h2>
        <p>{missing.length > 0 ? t('application.missing', { documents: missing.map((type) => t(`documents.${type}`)).join(' · ') }) : t('application.ready')}</p>
        <button type="button" className="button" disabled={send.isPending || missing.length > 0} onClick={() => send.mutate()}>{t('application.send')}</button>
        <Failure error={send.error} />
      </section>
    </div>
  );
}

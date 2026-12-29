import { useMutation, useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';
import { api } from '@shared/api/client';
import type { ProviderApplication, ProviderDocument } from '@shared/api/types';
import { formatDateTime, formatSize } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Failure } from '@shared/components/Failure';
import { Loaded } from '../components/Loaded';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { Status } from '../components/Status';

export function ReviewApplicationPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const { id = '' } = useParams();
  const path = `/admin/provider-applications/${encodeURIComponent(id)}`;
  const query = useQuery({ queryKey: [path], queryFn: () => api<ProviderApplication>(path) });
  return (
    <>
      <p className="mb-4"><Link className="text-sea underline" to={`/${language}/staff/applications`}>{t('staff.back')}</Link></p>
      <Loaded query={query}>{(application) => <Review path={path} application={application} />}</Loaded>
    </>
  );
}

function Review({ path, application }: { path: string; application: ProviderApplication }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { provider } = application;
  const act = useMutation({
    mutationFn: ({ action, ...body }: { action: string; reason?: string; version?: number }) =>
      api(action, { method: 'POST', body: JSON.stringify(body) }),
  });
  // The server refuses a decision about anything else than what is shown here.
  const { version } = application;
  const isStays = application.purpose === 'STAYS';
  const staffPath = `/admin/providers/${provider.id}`;
  const facts = [
    ['contactEmail', provider.contactEmail, 'ltr'], ['phone', provider.phone, 'ltr'], ['address', provider.address, 'auto'],
    ['registrationNumber', provider.registrationNumber, 'ltr'], ['description', provider.description, 'auto'],
  ] as const;
  return (
    <div className="max-w-3xl space-y-10">
      <div>
        <h1 className="text-4xl"><bdi>{provider.businessName}</bdi></h1>
        {isStays && <p className="mt-2 text-lg font-medium">{t('stays.title')}</p>}
        <p className="mt-3 flex flex-wrap items-center gap-3">
          <Status of="application" value={application.status} />
          {provider.status === 'SUSPENDED' && <Status of="provider" value="SUSPENDED" />}
          {application.submittedAt && <span className="text-muted">{t('staff.submitted', { date: formatDateTime(application.submittedAt, language) })}</span>}
        </p>
        {application.decisionReason && <p className="mt-4 whitespace-pre-line border-s-4 border-sun ps-4" dir="auto">{application.decisionReason}</p>}
      </div>
      <dl className="space-y-4">
        {facts.map(([label, value, direction]) => value && (
          <div key={label}>
            <dt className="text-sm text-muted">{t(`business.${label}`)}</dt>
            <dd className="whitespace-pre-line break-words"><bdi dir={direction}>{value}</bdi></dd>
          </div>
        ))}
        {!isStays && <div><dt className="text-sm text-muted">{t('application.sea')}</dt><dd>{t(application.offersSeaActivities ? 'common.yes' : 'common.no')}</dd></div>}
      </dl>
      <section>
        <h2 className="text-2xl">{t('documents.title')}</h2>
        <p className="mb-4 mt-2 text-muted">{t('staff.logged')}</p>
        <ul className="divide-y divide-line border-y border-line">
          {application.documents.map((document) => <Document key={document.id} path={path} document={document} />)}
        </ul>
        {application.documents.length === 0 && <p>{t('staff.noDocuments')}</p>}
      </section>
      <section className="space-y-4">
        <div className="flex flex-wrap gap-3">
          {application.status === 'SUBMITTED' && (
            <>
              <button type="button" className="button" disabled={act.isPending} onClick={() => act.mutate({ action: `${path}/approve`, version })}>{t('staff.approve')}</button>
              <ReasonDialog action={t('staff.requestChanges')} hint={t('staff.reasonShown')} disabled={act.isPending}
                            onConfirm={(reason) => act.mutate({ action: `${path}/request-changes`, reason, version })} />
              <ReasonDialog action={t('staff.reject')} hint={t('staff.reasonShown')} disabled={act.isPending}
                            onConfirm={(reason) => act.mutate({ action: `${path}/reject`, reason, version })} />
            </>
          )}
          {isStays && application.status === 'APPROVED' && provider.staysAllowed && (
            <ReasonDialog action={t('stays.withdraw')} hint={t('staff.reasonShown')} warning={t('stays.withdrawWarning')} disabled={act.isPending}
                          onConfirm={(reason) => act.mutate({ action: `${staffPath}/stays/withdraw`, reason })} />
          )}
          {provider.status === 'ACTIVE' && (
            <ReasonDialog action={t('staff.suspend')} hint={t('staff.reasonLogged')} disabled={act.isPending}
                          onConfirm={(reason) => act.mutate({ action: `${staffPath}/suspend`, reason })} />
          )}
          {provider.status === 'SUSPENDED' && (
            <button type="button" className="button" disabled={act.isPending} onClick={() => act.mutate({ action: `${staffPath}/reactivate` })}>{t('staff.reactivate')}</button>
          )}
        </div>
        <Failure error={act.error} />
      </section>
    </div>
  );
}

function Document({ path, document }: { path: string; document: ProviderDocument }) {
  const { t } = useTranslation();
  const language = useLanguage();
  // The link downloads the file, so this page stays open.
  const open = useMutation({
    mutationFn: () => api<{ url: string }>(`${path}/documents/${document.id}/link`, { method: 'POST' }),
    onSuccess: ({ url }) => window.location.assign(url),
  });
  return (
    <li className="flex flex-wrap items-center justify-between gap-x-6 gap-y-2 py-3">
      <span>{t(`documents.${document.type}`)} <span className="text-muted">· {formatSize(document.sizeBytes, language)}</span></span>
      {document.status === 'READY'
        ? <button type="button" className="button-quiet" disabled={open.isPending} onClick={() => open.mutate()}>{t('staff.download')}<span className="sr-only"> {t(`documents.${document.type}`)}</span></button>
        : <Status of="document" value={document.status} />}
      <Failure error={open.error} />
    </li>
  );
}

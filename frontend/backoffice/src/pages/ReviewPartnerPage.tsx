import { useMutation, useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';
import { api } from '@shared/api/client';
import type { Partner } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from '../components/Loaded';
import { Status } from '../components/Status';

export function ReviewPartnerPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const { id = '' } = useParams();
  const path = `/admin/partners/${encodeURIComponent(id)}`;
  const query = useQuery({ queryKey: [path], queryFn: () => api<Partner>(path) });
  return (
    <>
      <p className="mb-4"><Link className="text-sea underline" to={`/${language}/staff/partners`}>{t('staffPartner.back')}</Link></p>
      <Loaded query={query}>{(partner) => <Review path={path} partner={partner} />}</Loaded>
    </>
  );
}

function Review({ path, partner }: { path: string; partner: Partner }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const act = useMutation({
    mutationFn: ({ action, ...body }: { action: string; reason?: string; version?: number }) =>
      api(`${path}/${action}`, { method: 'POST', body: JSON.stringify(body) }),
  });
  // The server refuses a decision about anything else than what is shown here.
  const { status, version } = partner;
  const facts = [
    ['registrationNumber', partner.registrationNumber, 'ltr'], ['phone', partner.phone, 'ltr'],
    ['contactEmail', partner.contactEmail, 'ltr'], ['address', partner.address, 'auto'],
  ] as const;
  return (
    <div className="max-w-3xl space-y-10">
      <div>
        <h1 className="text-4xl"><bdi>{partner.name}</bdi></h1>
        <p className="mt-3 flex flex-wrap items-center gap-3">
          <Status of="partner" value={status} />
          <span className="text-muted">{t('staff.submitted', { date: formatDateTime(partner.submittedAt, language) })}</span>
          {partner.decidedAt && <span className="text-muted">{t('staffPartner.decided', { date: formatDateTime(partner.decidedAt, language) })}</span>}
        </p>
        {partner.reason && <p className="mt-4 whitespace-pre-line border-s-4 border-sun ps-4" dir="auto">{partner.reason}</p>}
      </div>
      <dl className="space-y-4">
        {facts.map(([label, value, direction]) => (
          <div key={label}><dt className="text-sm text-muted">{t(`business.${label}`)}</dt><dd className="break-words"><bdi dir={direction}>{value}</bdi></dd></div>
        ))}
        {partner.code && <div><dt className="text-sm text-muted">{t('staffPartner.code')}</dt><dd className="break-all"><bdi dir="ltr">{`${window.location.origin}/h/${partner.code}`}</bdi></dd></div>}
      </dl>
      <section className="space-y-4">
        {status === 'SUBMITTED' && <p className="max-w-prose">{t('staffPartner.check')}</p>}
        <div className="flex flex-wrap gap-3">
          {status === 'SUBMITTED' && (
            <>
              <button type="button" className="button" disabled={act.isPending} onClick={() => act.mutate({ action: 'accept', version })}>{t('staffPartner.accept')}</button>
              <ReasonDialog action={t('staffPartner.refuse')} hint={t('staffPartner.reason')} disabled={act.isPending} onConfirm={(reason) => act.mutate({ action: 'refuse', reason, version })} />
            </>
          )}
          {status === 'ACTIVE' && (
            <ReasonDialog action={t('staffPartner.suspend')} hint={t('staffPartner.reason')} warning={t('staffPartner.suspendWarning')} disabled={act.isPending}
                          onConfirm={(reason) => act.mutate({ action: 'suspend', reason })} />
          )}
          {status === 'SUSPENDED' && (
            <button type="button" className="button" disabled={act.isPending} onClick={() => act.mutate({ action: 'reactivate' })}>{t('staffPartner.reactivate')}</button>
          )}
        </div>
        <Failure error={act.error} />
      </section>
    </div>
  );
}

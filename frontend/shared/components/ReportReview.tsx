import { useMutation } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { api } from '../api/client';
import type { ReportTarget } from '../api/types';
import { Failure } from './Failure';
import { ReasonDialog } from './ReasonDialog';

export const reportLink = 'inline-flex min-h-6 cursor-pointer items-center text-sm text-muted underline underline-offset-4 hover:text-ink';

/** For somebody who is signed in. The text stays online until the staff decide. */
export function ReportReview({ review, target }: { review: string; target: ReportTarget }) {
  const { t } = useTranslation();
  const report = useMutation({
    mutationFn: (reason: string) => api(`/reviews/${review}/reports`, { method: 'POST', body: JSON.stringify({ target, reason }) }),
  });
  if (report.isSuccess) return <p role="status" className="text-sm">{t('report.sent')}</p>;
  return (
    <>
      <ReasonDialog action={t(`report.${target}`)} hint={t('report.reason')} maxLength={1000} className={reportLink} disabled={report.isPending} onConfirm={(reason) => report.mutate(reason)} />
      <Failure error={report.error} />
    </>
  );
}

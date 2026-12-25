import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';

/** Empty and error states share one look; only errors are announced and can be retried. */
export function Notice({ children, onRetry }: { children: ReactNode; onRetry?: () => void }) {
  const { t } = useTranslation();
  return (
    <div role={onRetry ? 'alert' : undefined} className="flex flex-col items-start gap-4 border-s-4 border-line py-2 ps-5 text-muted">
      <p>{children}</p>
      {onRetry && <button type="button" className="button-quiet" onClick={onRetry}>{t('common.retry')}</button>}
    </div>
  );
}

export function Loading() {
  const { t } = useTranslation();
  return <p role="status" className="animate-pulse text-muted motion-reduce:animate-none">{t('common.loading')}</p>;
}

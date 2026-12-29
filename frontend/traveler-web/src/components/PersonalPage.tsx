import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { useLocation } from 'react-router';
import { useCarry } from '@/components/Hotel';
import { useSession } from '@shared/useSession';
import { Loading, Notice } from '@shared/components/Notice';

/** Loads nothing on the server. The content appears in the browser once the session is known. */
export function PersonalPage({ title, children }: { title: string; children: ReactNode }) {
  const { t } = useTranslation();
  const { pathname } = useLocation();
  const carry = useCarry();
  const session = useSession();
  return (
    <div className="page py-10">
      <h1 className="mb-8 text-4xl">{title}</h1>
      {session.isPending && <Loading />}
      {session.isError && <Notice onRetry={() => void session.refetch()}>{t('error.unavailable')}</Notice>}
      {session.data && !session.data.authenticated && (
        <>
          <Notice>{t('common.signInFirst')}</Notice>
          <a className="button mt-6" href={`/login?returnTo=${encodeURIComponent(carry(pathname))}`}>{t('nav.signIn')}</a>
        </>
      )}
      {session.data?.authenticated && children}
    </div>
  );
}

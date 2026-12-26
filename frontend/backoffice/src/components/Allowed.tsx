import { useTranslation } from 'react-i18next';
import { Outlet } from 'react-router';
import { Notice } from '@shared/components/Notice';
import { useSession } from '@shared/useSession';

/** Without a login the page stays as it was, with the notice of the shell above it; the server refuses the rest. */
export function Allowed({ roles }: { roles: string[] }) {
  const { t } = useTranslation();
  const { data: session } = useSession();
  if (!session?.authenticated || session.roles.some((role) => roles.includes(role))) return <Outlet />;
  return <><h1 className="mb-6 text-4xl">{t('nav.title')}</h1><Notice>{t('common.noAccess')}</Notice></>;
}

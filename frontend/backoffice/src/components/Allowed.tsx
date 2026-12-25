import { useTranslation } from 'react-i18next';
import { Outlet } from 'react-router';
import { Notice } from '@shared/components/Notice';
import { useSession } from '@shared/useSession';

export function Allowed({ roles }: { roles: string[] }) {
  const { t } = useTranslation();
  const { data: session } = useSession();
  if (session?.roles.some((role) => roles.includes(role))) return <Outlet />;
  return <><h1 className="mb-6 text-4xl">{t('nav.title')}</h1><Notice>{t('common.noAccess')}</Notice></>;
}

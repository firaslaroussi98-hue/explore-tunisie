import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

export function StatusFilter({ of, statuses, current }: { of: 'application' | 'activity' | 'refunds' | 'reviews'; statuses: string[]; current: string }) {
  const { t } = useTranslation();
  return (
    <nav aria-label={t('staff.filter')} className="mb-6 flex flex-wrap gap-x-6">
      {statuses.map((value) => (
        <Link key={value} to={`?status=${value}`} aria-current={value === current ? 'true' : undefined}
              className="inline-flex min-h-11 items-center text-sea underline-offset-8 hover:underline aria-[current=true]:font-medium aria-[current=true]:underline">
          {t(`status.${of}.${value}`)}
        </Link>
      ))}
    </nav>
  );
}

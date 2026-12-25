import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';

/** The page number lives in the address, so it can be shared and survives a reload. */
export function Pager({ page, totalPages }: { page: number; totalPages: number }) {
  const { t } = useTranslation();
  const [search] = useSearchParams();
  if (totalPages <= 1) return null;
  const to = (target: number) => `?${new URLSearchParams({ ...Object.fromEntries(search), page: String(target) })}`;
  return (
    <nav className="mt-8 flex items-center gap-4" aria-label={t('common.page', { page: page + 1, pages: totalPages })}>
      {page > 0 && <Link className="button-quiet" to={to(page - 1)}>{t('common.previous')}</Link>}
      <span>{t('common.page', { page: page + 1, pages: totalPages })}</span>
      {page + 1 < totalPages && <Link className="button-quiet" to={to(page + 1)}>{t('common.next')}</Link>}
    </nav>
  );
}

export function pageNumber(value: string | null): number {
  const page = Number(value ?? 0);
  return Number.isInteger(page) && page > 0 ? page : 0;
}

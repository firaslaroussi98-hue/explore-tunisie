import { useTranslation } from 'react-i18next';
import { Link } from 'react-router-dom';

export function NotFoundPage() {
  const { t } = useTranslation();
  return (
    <div className="state">
      <h1>404</h1>
      <p>{t('common.notFound')}</p>
      <Link to="/">{t('nav.home')}</Link>
    </div>
  );
}

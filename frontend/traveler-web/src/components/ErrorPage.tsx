import { useTranslation } from 'react-i18next';
import { useLanguage } from '@shared/useLanguage';

export function ErrorPage({ kind }: { kind: 'notFound' | 'unavailable' }) {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <div className="page flex min-h-[60vh] flex-col items-start justify-center gap-4 py-16">
      <title>{t(`error.${kind}`)}</title>
      <h1 className="text-3xl">{t(`error.${kind}`)}</h1>
      <p className="text-muted">{t(`error.${kind}Hint`)}</p>
      {/* Full page loads on purpose: after an error, start from a clean state. */}
      {kind === 'unavailable'
        ? <a className="button" href="">{t('common.retry')}</a>
        : <a className="button" href={`/${language}`}>{t('common.home')}</a>}
    </div>
  );
}

import { useTranslation } from 'react-i18next';
import { ApiError } from './api/client';
import { formatDateTime } from './format';
import { useLanguage } from './useLanguage';

/** The text for an error, from its stable code. */
export function useProblem() {
  const { t, i18n } = useTranslation();
  const language = useLanguage();
  return (error: unknown): string => {
    const key = error instanceof ApiError ? `problem.${error.code}` : '';
    if (!key || !i18n.exists(key)) return t('problem.other');
    const { availableAt } = (error as ApiError).facts;
    return t(key, typeof availableAt === 'string' ? { availableAt: formatDateTime(availableAt, language) } : {});
  };
}

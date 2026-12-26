import { useTranslation } from 'react-i18next';
import { ApiError } from '@shared/api/client';

/** The text for an error, from its stable code. */
export function useProblem() {
  const { t, i18n } = useTranslation();
  return (error: unknown): string => {
    const key = error instanceof ApiError ? `problem.${error.code}` : '';
    return key && i18n.exists(key) ? t(key) : t('problem.other');
  };
}

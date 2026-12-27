import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { api } from '@shared/api/client';
import { cancellationText, type CancellationRules } from '@shared/cancellation';
import { useLanguage } from '@shared/useLanguage';

/** The name of a cancellation rule with what it means today, from the service that applies it. */
export function useCancellation(): (policy: string) => string {
  const { t } = useTranslation();
  const language = useLanguage();
  const { data, isError } = useQuery({
    queryKey: ['/cancellation-policies'], queryFn: () => api<CancellationRules>('/cancellation-policies'), staleTime: 10 * 60_000,
  });
  return (policy) => {
    const name = t(`activity.policy.${policy}`);
    const steps = data?.find((rule) => rule.policy === policy)?.steps;
    if (steps) return `${name} — ${cancellationText(steps, language)}`;
    return isError ? `${name} — ${t('activity.policyUnavailable')}` : name;
  };
}

import { formatPeriod } from './format';
import type { Language } from './languages';

/** What comes back until so many hours before the start, as the service that decides it says. */
export interface CancellationStep { hours: number; percent: number }
export type CancellationRules = { policy: string; steps: CancellationStep[] }[];

interface Words {
  full: string;
  until: (share: string, period: string) => string;
  untilStart: (share: string) => string;
  part: (percent: number) => string;
  then: string;
  after: string;
  nothing: string;
}

const words: Record<Language, Words> = {
  fr: {
    full: 'remboursement complet', part: (percent) => `remboursement de ${percent} %`,
    until: (share, period) => `${share} jusqu’à ${period} avant`, untilStart: (share) => `${share} jusqu’au départ`,
    then: ', puis ', after: 'Ensuite, rien n’est remboursé.', nothing: 'Rien n’est remboursé si vous annulez.',
  },
  ar: {
    full: 'استرجاع كامل المبلغ', part: (percent) => `استرجاع ${percent}٪ من المبلغ`,
    until: (share, period) => `${share} حتى ${period} قبل الموعد`, untilStart: (share) => `${share} حتى موعد الانطلاق`,
    then: '، ثم ', after: 'بعد ذلك لا يُسترجع أي مبلغ.', nothing: 'لا يُسترجع أي مبلغ عند الإلغاء.',
  },
  en: {
    full: 'full refund', part: (percent) => `${percent}% refunded`,
    until: (share, period) => `${share} until ${period} before`, untilStart: (share) => `${share} until the start`,
    then: ', then ', after: 'After that, nothing is refunded.', nothing: 'Nothing is refunded if you cancel.',
  },
};

/** The rule in words. It is made from the numbers of the service, so it can never promise something else than what is paid back. */
export function cancellationText(steps: CancellationStep[], language: Language): string {
  const { full, part, until, untilStart, then, after, nothing } = words[language];
  const paid = steps.filter(({ percent }) => percent > 0).sort((a, b) => b.hours - a.hours);
  if (paid.length === 0) return nothing;
  const parts = paid.map(({ hours, percent }) => {
    const share = percent >= 100 ? full : part(percent);
    return hours === 0 ? untilStart(share) : until(share, formatPeriod(hours, language));
  });
  const text = parts.join(then);
  return `${text.charAt(0).toUpperCase()}${text.slice(1)}. ${paid.at(-1)!.hours === 0 ? '' : after}`.trim();
}

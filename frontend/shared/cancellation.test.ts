import { expect, it } from 'vitest';
import { cancellationText as words } from './cancellation';

/** Formatters put special spaces between a number and its unit. */
const cancellationText: typeof words = (steps, language) => words(steps, language).replace(/\s/g, ' ');

const moderate = [{ hours: 24, percent: 50 }, { hours: 72, percent: 100 }];

it('says the rules of the service in words, the earliest first', () => {
  expect(cancellationText(moderate, 'en')).toBe('Full refund until 72 hours before, then 50% refunded until 24 hours before. After that, nothing is refunded.');
  expect(cancellationText(moderate, 'fr')).toBe('Remboursement complet jusqu’à 72 heures avant, puis remboursement de 50 % jusqu’à 24 heures avant. Ensuite, rien n’est remboursé.');
  expect(cancellationText(moderate, 'ar')).toContain('استرجاع كامل المبلغ حتى 72 ساعة قبل الموعد، ثم استرجاع 50٪ من المبلغ حتى 24 ساعة قبل الموعد.');
});

it('counts long periods in days, and knows rules without a refund or without an end', () => {
  expect(cancellationText([{ hours: 168, percent: 50 }], 'en')).toBe('50% refunded until 7 days before. After that, nothing is refunded.');
  expect(cancellationText([{ hours: 100, percent: 100 }], 'en')).toContain('100 hours');
  expect(cancellationText([{ hours: 0, percent: 100 }], 'en')).toBe('Full refund until the start.');
  expect(cancellationText([], 'en')).toBe('Nothing is refunded if you cancel.');
});

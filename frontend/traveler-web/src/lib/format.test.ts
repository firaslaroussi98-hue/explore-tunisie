import { describe, expect, it } from 'vitest';
import { formatDateTime, formatMoney } from './format';

describe('money', () => {
  it('reads millimes, not dinars', () => {
    expect(formatMoney(90_500, 'TND', 'fr')).toMatch(/^90,500\s/);
    expect(formatMoney(90_500, 'EUR', 'en')).toBe('€905.00');
  });
});

describe('dates', () => {
  it('are shown in Tunisian time whatever the device', () => {
    expect(formatDateTime('2026-07-01T07:30:00Z', 'fr')).toBe('mercredi 1 juillet 2026 à 08:30');
  });
});

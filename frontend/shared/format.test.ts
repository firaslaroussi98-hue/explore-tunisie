import { describe, expect, it } from 'vitest';
import { byDay, formatDateTime, formatEuros, formatLength, formatMoney, parseDinars, toDinars } from './format';

describe('money', () => {
  it('reads millimes, not dinars', () => {
    expect(formatMoney(90_500, 'TND', 'fr')).toMatch(/^90,500\s/);
    expect(formatMoney(90_500, 'EUR', 'en')).toBe('€905.00');
  });

  it('says about how many whole euros it is', () => {
    expect([100_000, 101_400, 1].map((price) => formatEuros(price, 3380, 'en'))).toEqual(['€30', '€30', '€1']);
    expect(formatEuros(100_000, 3380, 'fr')).toMatch(/^30\s€$/);
    expect(formatEuros(100_000, 3380, 'ar')).toContain('30');
  });
});

describe('dates', () => {
  it('are shown in Tunisian time whatever the device', () => {
    expect(formatDateTime('2026-07-01T07:30:00Z', 'fr')).toBe('mercredi 1 juillet 2026 à 08:30');
  });
});

it('puts a session after midnight on its day in Tunisia', () => {
  const late = { startAt: '2027-01-31T23:30:00Z' };
  expect([...byDay([late])]).toEqual([['2027-02-01', [late]]]);
});

it('reads an amount as whole millimes', () => {
  expect(['45', '45,5', '45.050', ' 0,001 '].map(parseDinars)).toEqual([45000, 45500, 45050, 1]);
  expect(['', '-1', '1,2345', '1 000', '1e3', 'abc'].map(parseDinars)).toEqual([null, null, null, null, null, null]);
  expect([45000, 45500, 45050, 1].map(toDinars)).toEqual(['45', '45.5', '45.05', '0.001']);
});

it('says how many days and nights a trip has, and hours for the rest', () => {
  expect([1, 2].map((nights) => formatLength(nights * 1440, nights, 'fr').replace(/\s/g, ' '))).toEqual(['2 jours · 1 nuit', '3 jours · 2 nuits']);
  expect(formatLength(3000, 2, 'en')).toBe('3 days · 2 nights');
  expect([1, 2, 3, 12].map((nights) => formatLength(0, nights, 'ar').split(' · ')[1])).toEqual(['ليلة واحدة', 'ليلتان', '3 ليالٍ', '12 ليلة']);
  expect(formatLength(150, undefined, 'en')).toBe('2 hours 30 minutes');
});

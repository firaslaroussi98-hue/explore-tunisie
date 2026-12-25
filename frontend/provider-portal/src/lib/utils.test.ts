import { expect, it } from 'vitest';
import { formatCurrency, formatDateTime } from './utils';

it('reads amounts in millimes', () => {
  expect(formatCurrency(90_500, 'TND')).toMatch(/90\.500/);
});

it('shows Tunisian time whatever the device', () => {
  expect(formatDateTime('2026-07-01T23:30:00Z')).toContain('2 Jul 2026, 00:30');
});

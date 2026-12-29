import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { euroRate, forgetEuroRate } from './euroRate.server';

beforeEach(forgetEuroRate);
afterEach(() => { vi.useRealTimers(); });

test('one answer serves everybody for a minute', async () => {
  const ask = vi.fn(async () => ({ millimesPerEuro: 3380 }));
  expect(await euroRate(0, ask)).toBe(3380);
  expect(await euroRate(59_999, ask)).toBe(3380);
  expect(ask).toHaveBeenCalledTimes(1);
  await euroRate(60_000, ask);
  expect(ask).toHaveBeenCalledTimes(2);
});

test('without a rate, or without an answer, the pages show dinars only', async () => {
  expect(await euroRate(0, async () => ({}))).toBeNull();
  expect(await euroRate(70_000, async () => { throw new Error('down'); })).toBeNull();
});

test('a page does not wait for a service that hangs', async () => {
  vi.useFakeTimers();
  const rate = euroRate(0, () => new Promise(() => undefined));
  await vi.advanceTimersByTimeAsync(500);
  expect(await rate).toBeNull();
});

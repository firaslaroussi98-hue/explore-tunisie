import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { euroRate, forgetEuroRate } from './euroRate.server';

const rate = { millimesPerEuro: 3380, validUntil: new Date(200_000).toISOString() };

beforeEach(forgetEuroRate);
afterEach(() => { vi.useRealTimers(); });

test('one answer serves everybody for a minute', async () => {
  const ask = vi.fn(async () => rate);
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
  const answer = euroRate(0, () => new Promise(() => undefined));
  await vi.advanceTimersByTimeAsync(500);
  expect(await answer).toBeNull();
});

// Several processes serve the site, each with its own answer: for a minute one page would have the first rate and the next page not.
test('a rate that was just entered is seen within five seconds', async () => {
  expect(await euroRate(0, async () => ({}))).toBeNull();
  expect(await euroRate(4_999, async () => rate)).toBeNull();
  expect(await euroRate(5_000, async () => rate)).toBe(3380);
});

test('the last rate stays when the service does not answer, as long as it is valid', async () => {
  const down = async () => { throw new Error('down'); };
  expect(await euroRate(0, async () => rate)).toBe(3380);
  expect(await euroRate(60_000, down)).toBe(3380);
  expect(await euroRate(200_000, down)).toBeNull();
});

test('a rate that finance no longer gives is not kept', async () => {
  expect(await euroRate(0, async () => rate)).toBe(3380);
  expect(await euroRate(60_000, async () => ({}))).toBeNull();
  expect(await euroRate(65_000, async () => { throw new Error('down'); })).toBeNull();
});

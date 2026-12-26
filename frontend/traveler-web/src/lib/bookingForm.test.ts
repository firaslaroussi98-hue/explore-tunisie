import { expect, it } from 'vitest';
import { phoneDigits, requestKeys, timeLeft } from './bookingForm';

it('accepts the digits of an Arabic keyboard', () => {
  expect(phoneDigits('+٢١٦ ٢٠ ۰۱۹')).toBe('+216 20 019');
});

it('keeps the key of a repeated request and changes it with the content', () => {
  let count = 0;
  const keyFor = requestKeys(() => `key-${++count}`);
  expect([keyFor('a'), keyFor('a'), keyFor('b')]).toEqual(['key-1', 'key-1', 'key-2']);
});

it('counts down to zero', () => {
  const now = Date.parse('2027-01-01T10:00:00Z');
  expect(timeLeft('2027-01-01T10:14:05Z', now)).toBe('14:05');
  expect(timeLeft('2027-01-01T09:00:00Z', now)).toBe('0:00');
});

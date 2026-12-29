import { expect, it } from 'vitest';
import { qrModules, qrPath } from './qr';

it('draws a code with its three corners and white around it', () => {
  const { size, isDark } = qrModules('https://example.test/h/abcdefgh');
  const row = (y: number, from: number, to: number) => Array.from({ length: to - from }, (_, index) => (isDark(y, from + index) ? '#' : '.')).join('');
  expect(row(4, 0, 12)).toBe('....#######.');
  expect(row(5, 0, 12)).toBe('....#.....#.');
  expect(row(4, size - 11, size)).toBe('#######....');
  expect(row(size - 5, 0, 12)).toBe('....#######.');
  expect(row(3, 0, size)).not.toContain('#');
});

it('is another picture for another link', () => {
  expect(qrPath('https://example.test/h/abcdefgh').path).not.toBe(qrPath('https://example.test/h/abcdefgj').path);
});

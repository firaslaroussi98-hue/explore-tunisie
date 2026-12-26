import { expect, it } from 'vitest';
import { addDays, addMonths, daysOf, monthOr, weekday } from './month';

it('knows how long a month is and on which weekday it starts', () => {
  expect(daysOf('2028-02')).toHaveLength(29);
  expect(daysOf('2027-03').at(-1)).toBe('2027-03-31');
  expect([weekday('2027-02-01'), weekday('2027-01-31')]).toEqual([1, 7]);
});

it('moves over the end of a year', () => {
  expect([addMonths('2026-12', 1), addMonths('2027-01', -1), addDays('2026-12-31', 7)]).toEqual(['2027-01', '2026-12', '2027-01-07']);
});

it('ignores a month that is not one', () => {
  expect(['2027-13', '99999-01', 'x', null].map((value) => monthOr(value, '2027-01'))).toEqual(Array(4).fill('2027-01'));
});

import type { Category, Destination } from '@shared/api/types';
import { expect, it } from 'vitest';
import { isDay, isFiltered, readFilters, today, toQuery } from './searchFilters';

const categories = [{ id: 'c1', code: 'hiking' }] as Category[];
const destinations = [{ id: 'd1', slug: 'el-haouaria' }] as Destination[];
const read = (search: string) => readFilters(new URLSearchParams(search), categories, destinations);
const query = (search: string) => toQuery(read(search), categories, destinations).toString();

it('translates the address into the words of the API', () => {
  expect(query('q=kayak+de+mer&category=hiking&destination=el-haouaria&date=2027-05-01&price=60&duration=half&people=4&language=FR'))
    .toBe('q=kayak+de+mer&date=2027-05-01&categoryId=c1&destinationId=d1&maxPrice=60000&minDuration=120&maxDuration=240&people=4&language=FR');
  expect(query('duration=long')).toBe('minDuration=240');
});

it('ignores values that nobody could choose', () => {
  const odd = 'category=nothing&destination=mars&date=2027-02-30&price=1&duration=toString&people=-3&language=XX&page=4';
  expect(query(odd)).toBe('');
  expect(isFiltered(read(odd))).toBe(false);
  expect(isFiltered(read('q=mer'))).toBe(true);
  expect(read(`q=${'x'.repeat(500)}`).q).toHaveLength(100);
});

it('knows real days, and today in Tunisia', () => {
  expect([isDay('2028-02-29'), isDay('2027-02-29'), isDay('tomorrow'), isDay('')]).toEqual([true, false, false, false]);
  expect(today(new Date('2027-05-01T23:30:00Z'))).toBe('2027-05-02');
});

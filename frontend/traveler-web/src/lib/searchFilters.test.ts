import type { Category, Destination, Region } from '@shared/api/types';
import { expect, it } from 'vitest';
import { isDay, isFiltered, readFilters, readNear, today, toQuery, withChosen } from './searchFilters';

const categories = [{ id: 'c1', code: 'hiking' }] as Category[];
const regions = [{ id: 'r1', slug: 'cap-bon' }, { id: 'r2', slug: 'sahel' }] as Region[];
const destinations = [{ id: 'd1', slug: 'el-haouaria', regionId: 'r1' }] as Destination[];
const choices = { categories, regions, destinations };
const read = (search: string) => readFilters(new URLSearchParams(search), choices);
const query = (search: string) => toQuery(read(search), choices).toString();

it('translates the address into the words of the API', () => {
  expect(query('q=kayak+de+mer&category=hiking&destination=el-haouaria&date=2027-05-01&price=60&duration=half&people=4&language=FR'))
    .toBe('q=kayak+de+mer&date=2027-05-01&categoryId=c1&destinationId=d1&maxPrice=60000&minDuration=120&maxDuration=240&people=4&language=FR');
  expect(query('duration=long')).toBe('minDuration=240');
  expect([query('nights=without'), query('nights=with'), query('nights=2')]).toEqual(['withNights=false', 'withNights=true', '']);
});

it('ignores values that nobody could choose', () => {
  const odd = 'category=nothing&destination=mars&date=2027-02-30&price=1.5&duration=toString&people=-3&language=XX&page=4';
  expect(query(odd)).toBe('');
  expect(isFiltered(read(odd))).toBe(false);
  expect(isFiltered(read('q=mer'))).toBe(true);
  expect(read(`q=${'x'.repeat(500)}`).q).toHaveLength(100);
});

it('takes a price and a group that the assistant understood, and shows them in the lists', () => {
  expect(query('price=45&people=7')).toBe('maxPrice=45000&people=7');
  expect(['price=0', 'price=10000', 'people=51', 'people=1e1', 'price=045'].map(query)).toEqual(['', '', '', '', '']);
  expect([withChosen([30, 60], '45'), withChosen([30, 60], '60'), withChosen([30, 60], '')]).toEqual([[30, 45, 60], [30, 60], [30, 60]]);
});

it('drops a destination outside the chosen region', () => {
  expect(query('region=cap-bon&destination=el-haouaria')).toBe('regionId=r1&destinationId=d1');
  expect(query('region=sahel&destination=el-haouaria')).toBe('regionId=r2');
  expect(query('region=atlantis&destination=el-haouaria')).toBe('destinationId=d1');
});

it('offers a few distances only', () => {
  expect(['near=50', 'near=51', 'near=', ''].map((search) => readNear(new URLSearchParams(search)))).toEqual(['50', '', '', '']);
});

it('knows real days, and today in Tunisia', () => {
  expect([isDay('2028-02-29'), isDay('2027-02-29'), isDay('tomorrow'), isDay('')]).toEqual([true, false, false, false]);
  expect(today(new Date('2027-05-01T23:30:00Z'))).toBe('2027-05-02');
});

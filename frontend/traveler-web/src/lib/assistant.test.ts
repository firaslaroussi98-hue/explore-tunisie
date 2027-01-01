import { expect, it } from 'vitest';
import { searchOf } from './assistant';

it('opens the normal search with what was understood', () => {
  expect(searchOf({ destination: 'el-haouaria', category: 'hiking', people: 4, maxPrice: 60_000, date: '2027-01-02' }).toString())
    .toBe('date=2027-01-02&category=hiking&destination=el-haouaria&price=60&people=4');
  expect(searchOf({ words: 'Douz' }).toString()).toBe('q=Douz');
});

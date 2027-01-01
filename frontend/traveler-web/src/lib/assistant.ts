import type { AssistantSearch } from '@shared/api/types';

/** What the assistant understood, as the address of our normal search. */
export function searchOf({ region, destination, category, words, people, maxPrice, date }: AssistantSearch): URLSearchParams {
  const values = { q: words, date, category, region, destination, price: maxPrice && Math.floor(maxPrice / 1000), people };
  return new URLSearchParams(Object.entries(values).flatMap(([name, value]) => (value ? [[name, String(value)]] : [])));
}

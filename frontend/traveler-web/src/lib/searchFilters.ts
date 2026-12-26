import type { Category, Destination } from '@shared/api/types';

/** Highest price in dinars, as offered in the list. */
export const prices = [30, 60, 100, 200];
/** In minutes. */
export const durations = { short: { max: 120 }, half: { min: 120, max: 240 }, long: { min: 240 } } as const;
export const groups = [1, 2, 3, 4, 5, 6, 8, 10, 15, 20];
export const spokenLanguages = ['AR', 'FR', 'EN', 'IT', 'DE', 'ES'];

export const filterNames = ['q', 'date', 'category', 'destination', 'price', 'duration', 'people', 'language'] as const;
export type FilterName = (typeof filterNames)[number];
export type Filters = Record<FilterName, string>;

export function isDay(value: string): boolean {
  const day = /^20\d\d-\d\d-\d\d$/.test(value) ? new Date(`${value}T00:00:00Z`) : null;
  return !!day && !Number.isNaN(day.getTime()) && day.toISOString().startsWith(value);
}

/** The filters live in the address, which anybody can write: an unknown value counts as no filter. */
export function readFilters(search: URLSearchParams, categories: Category[], destinations: Destination[]): Filters {
  const known: Record<FilterName, (value: string) => boolean> = {
    q: () => true,
    date: isDay,
    category: (value) => categories.some(({ code }) => code === value),
    destination: (value) => destinations.some(({ slug }) => slug === value),
    price: (value) => prices.map(String).includes(value),
    duration: (value) => Object.hasOwn(durations, value),
    people: (value) => groups.map(String).includes(value),
    language: (value) => spokenLanguages.includes(value),
  };
  return Object.fromEntries(filterNames.map((name) => {
    const value = (search.get(name) ?? '').trim().slice(0, 100);
    return [name, known[name](value) ? value : ''];
  })) as Filters;
}

export const isFiltered = (filters: Filters) => filterNames.some((name) => filters[name]);

/** The same filters in the words of the API. */
export function toQuery(filters: Filters, categories: Category[], destinations: Destination[]): URLSearchParams {
  const duration: { min?: number; max?: number } = durations[filters.duration as keyof typeof durations] ?? {};
  const values = {
    q: filters.q,
    date: filters.date,
    categoryId: categories.find(({ code }) => code === filters.category)?.id,
    destinationId: destinations.find(({ slug }) => slug === filters.destination)?.id,
    maxPrice: filters.price && Number(filters.price) * 1000,
    minDuration: duration.min,
    maxDuration: duration.max,
    people: filters.people,
    language: filters.language,
  };
  return new URLSearchParams(Object.entries(values).flatMap(([name, value]) => (value ? [[name, String(value)]] : [])));
}

/** Today in Tunisia, whatever the clock of the visitor says. */
export const today = (now = new Date()) => new Intl.DateTimeFormat('en-CA', { timeZone: 'Africa/Tunis' }).format(now);

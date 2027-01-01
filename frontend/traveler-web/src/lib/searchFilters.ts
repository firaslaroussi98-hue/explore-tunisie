import type { Category, Destination, Region } from '@shared/api/types';
import { dayOf } from '@shared/format';

/** Highest price in dinars, as offered in the list. The assistant may choose another one. */
export const prices = [30, 60, 100, 200];
/** In minutes. */
export const durations = { short: { max: 120 }, half: { min: 120, max: 240 }, long: { min: 240 } } as const;
export const nights = { without: false, with: true } as const;
export const groups = [1, 2, 3, 4, 5, 6, 8, 10, 15, 20];
export const spokenLanguages = ['AR', 'FR', 'EN', 'IT', 'DE', 'ES'];

/** Kilometres around the visitor. */
export const distances = [10, 25, 50, 100, 200];
export const usualDistance = 50;

export const filterNames = ['q', 'date', 'category', 'region', 'destination', 'price', 'duration', 'nights', 'people', 'language'] as const;
export type FilterName = (typeof filterNames)[number];
export type Filters = Record<FilterName, string>;

export function isDay(value: string): boolean {
  const day = /^20\d\d-\d\d-\d\d$/.test(value) ? new Date(`${value}T00:00:00Z`) : null;
  return !!day && !Number.isNaN(day.getTime()) && day.toISOString().startsWith(value);
}

const isWhole = (value: string, most: number) => /^[1-9]\d{0,3}$/.test(value) && Number(value) <= most;

/** The list with the value of the address, when it is not one of the usual ones. */
export const withChosen = (usual: number[], chosen: string) =>
  (chosen && !usual.includes(Number(chosen)) ? [...usual, Number(chosen)].sort((a, b) => a - b) : usual);

/** What can be chosen, as the services give it. */
export interface Choices {
  categories: Category[];
  regions: Region[];
  destinations: Destination[];
}

/** The filters live in the address, which anybody can write: an unknown value counts as no filter. */
export function readFilters(search: URLSearchParams, { categories, regions, destinations }: Choices): Filters {
  const region = regions.find(({ slug }) => slug === search.get('region'));
  const known: Record<FilterName, (value: string) => boolean> = {
    q: () => true,
    date: isDay,
    category: (value) => categories.some(({ code }) => code === value),
    region: () => !!region,
    // Another region was chosen after it.
    destination: (value) => destinations.some(({ slug, regionId }) => slug === value && (!region || regionId === region.id)),
    price: (value) => isWhole(value, 9999),
    duration: (value) => Object.hasOwn(durations, value),
    nights: (value) => Object.hasOwn(nights, value),
    people: (value) => isWhole(value, 50),
    language: (value) => spokenLanguages.includes(value),
  };
  return Object.fromEntries(filterNames.map((name) => {
    const value = (search.get(name) ?? '').trim().slice(0, 100);
    return [name, known[name](value) ? value : ''];
  })) as Filters;
}

export const isFiltered = (filters: Filters) => filterNames.some((name) => filters[name]);

/** The same filters in the words of the API. */
export function toQuery(filters: Filters, { categories, regions, destinations }: Choices): URLSearchParams {
  const duration: { min?: number; max?: number } = durations[filters.duration as keyof typeof durations] ?? {};
  const values = {
    q: filters.q,
    date: filters.date,
    categoryId: categories.find(({ code }) => code === filters.category)?.id,
    regionId: regions.find(({ slug }) => slug === filters.region)?.id,
    destinationId: destinations.find(({ slug }) => slug === filters.destination)?.id,
    maxPrice: filters.price && Number(filters.price) * 1000,
    minDuration: duration.min,
    maxDuration: duration.max,
    withNights: filters.nights && String(nights[filters.nights as keyof typeof nights]),
    people: filters.people,
    language: filters.language,
  };
  return new URLSearchParams(Object.entries(values).flatMap(([name, value]) => (value ? [[name, String(value)]] : [])));
}

/** The distance of "Near me", or nothing. */
export const readNear = (search: URLSearchParams) => distances.map(String).find((km) => km === search.get('near')) ?? '';

/** Today in Tunisia, whatever the clock of the visitor says. */
export const today = (now = new Date()) => dayOf(now.getTime());

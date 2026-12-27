import type { Language } from '@shared/languages';

const locales: Record<Language, string> = { fr: 'fr-TN', ar: 'ar-TN', en: 'en-GB' };
const timeZone = 'Africa/Tunis';

/** Amounts arrive as integers in minor units: 90000 is 90 TND (1 TND = 1000 millimes). */
export function formatMoney(minorUnits: number, currency: string, language: Language): string {
  const format = new Intl.NumberFormat(locales[language], { style: 'currency', currency });
  const digits = format.resolvedOptions().maximumFractionDigits ?? 2;
  return format.format(minorUnits / 10 ** digits);
}

/** "45,5" typed by a person becomes 45500 millimes, without decimals in between. Null when it is not an amount. */
export function parseDinars(typed: string): number | null {
  const [, dinars, millimes = ''] = /^(\d{1,6})(?:[.,](\d{1,3}))?$/.exec(typed.trim()) ?? [];
  return dinars === undefined ? null : Number(dinars + millimes.padEnd(3, '0'));
}

/** The other way round, for an input: 45500 becomes "45.5". */
export function toDinars(millimes: number): string {
  const rest = String(millimes % 1000).padStart(3, '0').replace(/0+$/, '');
  return `${Math.floor(millimes / 1000)}${rest && `.${rest}`}`;
}

export function formatDateTime(instant: string, language: Language): string {
  return new Intl.DateTimeFormat(locales[language], { dateStyle: 'full', timeStyle: 'short', timeZone, hourCycle: 'h23' })
    .format(new Date(instant));
}

export function formatTime(instant: string, language: Language): string {
  return new Intl.DateTimeFormat(locales[language], { timeStyle: 'short', timeZone, hourCycle: 'h23' }).format(new Date(instant));
}

/** The day in Tunisia, as 2027-01-31. */
export function dayOf(instant: string | number): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(instant));
}

/** Sessions by their day in Tunisia, in the order they came. (Map.groupBy is missing on older phones.) */
export function byDay<T extends { startAt: string }>(sessions: T[]): Map<string, T[]> {
  const days = new Map<string, T[]>();
  for (const session of sessions) {
    const day = dayOf(session.startAt);
    days.set(day, [...(days.get(day) ?? []), session]);
  }
  return days;
}

/** An average of reviews: 4.33 becomes "4,3". */
export function formatRating(average: number, language: Language): string {
  return new Intl.NumberFormat(locales[language], { maximumFractionDigits: 1 }).format(average);
}

export function formatMonth(month: string, language: Language): string {
  return new Intl.DateTimeFormat(locales[language], { month: 'long', year: 'numeric', timeZone: 'UTC' }).format(new Date(`${month}-01T00:00:00Z`));
}

/** A day like 2027-01-31, which has no time of its own. */
export function formatDay(day: string, language: Language, weekday: 'long' | 'short' = 'long'): string {
  return new Intl.DateTimeFormat(locales[language], { weekday, day: 'numeric', month: weekday, timeZone: 'UTC' }).format(new Date(`${day}T00:00:00Z`));
}

export function formatDate(instant: string, language: Language): string {
  return new Intl.DateTimeFormat(locales[language], { dateStyle: 'long', timeZone }).format(new Date(instant));
}

export function formatDuration(minutes: number, language: Language): string {
  const unit = (value: number, name: 'hour' | 'minute') =>
    new Intl.NumberFormat(locales[language], { style: 'unit', unit: name, unitDisplay: 'long' }).format(value);
  const parts = [Math.floor(minutes / 60), minutes % 60];
  return [parts[0] ? unit(parts[0], 'hour') : '', parts[1] ? unit(parts[1], 'minute') : ''].filter(Boolean).join(' ');
}

export function formatSize(bytes: number, language: Language): string {
  const [value, unit] = bytes < 1_000_000 ? [Math.max(1, Math.round(bytes / 1000)), 'kilobyte'] : [bytes / 1_000_000, 'megabyte'];
  return new Intl.NumberFormat(locales[language], { style: 'unit', unit, maximumFractionDigits: 1 }).format(value);
}

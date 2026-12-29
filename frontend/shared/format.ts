import type { Language } from '@shared/languages';

const locales: Record<Language, string> = { fr: 'fr-TN', ar: 'ar-TN', en: 'en-GB' };
const timeZone = 'Africa/Tunis';

/** Making a formatter is slow, and a page of the search needs dozens: each kind is made once. There are few kinds. */
function once<Options, Format>(make: (locale: string, options: Options) => Format): (locale: string, options: Options) => Format {
  const made = new Map<string, Format>();
  return (locale, options) => {
    const kind = locale + JSON.stringify(options);
    let format = made.get(kind);
    if (!format) made.set(kind, format = make(locale, options));
    return format;
  };
}
const numbers = once((locale, options: Intl.NumberFormatOptions) => new Intl.NumberFormat(locale, options));
const dates = once((locale, options: Intl.DateTimeFormatOptions) => new Intl.DateTimeFormat(locale, options));

/** Amounts arrive as integers in minor units: 90000 is 90 TND (1 TND = 1000 millimes). */
export function formatMoney(minorUnits: number, currency: string, language: Language): string {
  const format = numbers(locales[language], { style: 'currency', currency });
  const digits = format.resolvedOptions().maximumFractionDigits ?? 2;
  return format.format(minorUnits / 10 ** digits);
}

/** A whole number: the rate is only good for "about". Never for something that is paid. */
export function formatEuros(millimes: number, millimesPerEuro: number, language: Language): string {
  return numbers(locales[language], { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 }).format(Math.max(1, Math.round(millimes / millimesPerEuro)));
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
  return dates(locales[language], { dateStyle: 'full', timeStyle: 'short', timeZone, hourCycle: 'h23' })
    .format(new Date(instant));
}

export function formatTime(instant: string, language: Language): string {
  return dates(locales[language], { timeStyle: 'short', timeZone, hourCycle: 'h23' }).format(new Date(instant));
}

/** The day in Tunisia, as 2027-01-31. */
export function dayOf(instant: string | number): string {
  return dates('en-CA', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(instant));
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
  return numbers(locales[language], { maximumFractionDigits: 1 }).format(average);
}

export function formatMonth(month: string, language: Language): string {
  return dates(locales[language], { month: 'long', year: 'numeric', timeZone: 'UTC' }).format(new Date(`${month}-01T00:00:00Z`));
}

/** A day like 2027-01-31, which has no time of its own. */
export function formatDay(day: string, language: Language, weekday: 'long' | 'short' = 'long'): string {
  return dates(locales[language], { weekday, day: 'numeric', month: weekday, timeZone: 'UTC' }).format(new Date(`${day}T00:00:00Z`));
}

export function formatDate(instant: string, language: Language): string {
  return dates(locales[language], { dateStyle: 'long', timeZone }).format(new Date(instant));
}

export function formatDuration(minutes: number, language: Language): string {
  const unit = (value: number, name: 'hour' | 'minute') =>
    numbers(locales[language], { style: 'unit', unit: name, unitDisplay: 'long' }).format(value);
  const parts = [Math.floor(minutes / 60), minutes % 60];
  return [parts[0] ? unit(parts[0], 'hour') : '', parts[1] ? unit(parts[1], 'minute') : ''].filter(Boolean).join(' ');
}

/** Up to three days in hours, then in days when they are whole: "72 hours", "7 days". */
export function formatPeriod(hours: number, language: Language): string {
  const inDays = hours > 72 && hours % 24 === 0;
  return numbers(locales[language], { style: 'unit', unit: inDays ? 'day' : 'hour', unitDisplay: 'long' }).format(inDays ? hours / 24 : hours);
}

export function formatSize(bytes: number, language: Language): string {
  const [value, unit] = bytes < 1_000_000 ? [Math.max(1, Math.round(bytes / 1000)), 'kilobyte'] : [bytes / 1_000_000, 'megabyte'];
  return numbers(locales[language], { style: 'unit', unit, maximumFractionDigits: 1 }).format(value);
}

/** Intl knows no unit for nights. */
const nightWords: Record<Language, Partial<Record<Intl.LDMLPluralRule, string>> & { other: string }> = {
  fr: { one: '# nuit', other: '# nuits' },
  ar: { one: 'ليلة واحدة', two: 'ليلتان', few: '# ليالٍ', other: '# ليلة' },
  en: { one: '# night', other: '# nights' },
};

export function formatNights(nights: number, language: Language): string {
  const words = nightWords[language];
  return (words[new Intl.PluralRules(language).select(nights)] ?? words.other).replace('#', String(nights));
}

/** "3 days · 2 nights" for a trip, hours and minutes for everything else. */
export function formatLength(minutes: number, nights: number | null | undefined, language: Language): string {
  if (!nights) return formatDuration(minutes, language);
  return `${numbers(locales[language], { style: 'unit', unit: 'day', unitDisplay: 'long' }).format(nights + 1)} · ${formatNights(nights, language)}`;
}

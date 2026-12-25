import type { Language } from '@shared/languages';

const locales: Record<Language, string> = { fr: 'fr-TN', ar: 'ar-TN', en: 'en-GB' };
const timeZone = 'Africa/Tunis';

/** Amounts arrive as integers in minor units: 90000 is 90 TND (1 TND = 1000 millimes). */
export function formatMoney(minorUnits: number, currency: string, language: Language): string {
  const format = new Intl.NumberFormat(locales[language], { style: 'currency', currency });
  const digits = format.resolvedOptions().maximumFractionDigits ?? 2;
  return format.format(minorUnits / 10 ** digits);
}

export function formatDateTime(instant: string, language: Language): string {
  return new Intl.DateTimeFormat(locales[language], { dateStyle: 'full', timeStyle: 'short', timeZone, hourCycle: 'h23' })
    .format(new Date(instant));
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

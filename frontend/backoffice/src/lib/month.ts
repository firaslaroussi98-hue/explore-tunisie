/** Months and days as text, like 2027-01 and 2027-01-31, so that no time zone can move them. */
const inUtc = (day: string) => new Date(`${day}T00:00:00Z`);

export function addDays(day: string, days: number): string {
  return new Date(inUtc(day).getTime() + days * 86_400_000).toISOString().slice(0, 10);
}

export function addMonths(month: string, months: number): string {
  const [year = 0, number = 1] = month.split('-').map(Number);
  return new Date(Date.UTC(year, number - 1 + months, 1)).toISOString().slice(0, 7);
}

/** From the address, so anything can stand there. The service accepts about the same years. */
export function monthOr(value: string | null, otherwise: string): string {
  return value && /^20\d\d-(0[1-9]|1[0-2])$/.test(value) ? value : otherwise;
}

export function daysOf(month: string): string[] {
  const first = `${month}-01`;
  const count = Math.round((inUtc(`${addMonths(month, 1)}-01`).getTime() - inUtc(first).getTime()) / 86_400_000);
  return Array.from({ length: count }, (_, index) => addDays(first, index));
}

/** 1 is Monday, 7 is Sunday: the week in Tunisia starts on Monday. */
export function weekday(day: string): number {
  return inUtc(day).getUTCDay() || 7;
}

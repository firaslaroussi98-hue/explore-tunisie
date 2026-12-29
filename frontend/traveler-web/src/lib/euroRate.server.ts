import { api } from '@shared/api/client';
import type { EuroRate } from '@shared/api/types';

const keepFor = 60_000;
const patience = 500;
let known: { until: number; rate: Promise<number | null> } | undefined;

/**
 * What a euro costs in millimes, or null: then the pages show dinars only. It is less important than the page, so nobody waits long for it, and
 * one answer serves everybody for a minute.
 */
export function euroRate(now = Date.now(), ask = () => api<EuroRate>('/euro-rate')): Promise<number | null> {
  if (!known || known.until <= now) {
    let timer: ReturnType<typeof setTimeout> | undefined;
    const late = new Promise<null>((resolve) => { timer = setTimeout(() => resolve(null), patience); });
    const answer = ask().then((rate) => rate.millimesPerEuro ?? null, () => null).finally(() => clearTimeout(timer));
    known = { until: now + keepFor, rate: Promise.race([answer, late]) };
  }
  return known.rate;
}

/** For tests. */
export const forgetEuroRate = () => { known = undefined; };

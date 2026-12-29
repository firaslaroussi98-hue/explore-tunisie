import { api } from '@shared/api/client';
import type { EuroRate } from '@shared/api/types';

const keepFor = 60_000;
const keepNothingFor = 5_000;
const patience = 500;
let known: { until: number; rate: Promise<number | null> } | undefined;
let last: EuroRate = {};

/**
 * What a euro costs in millimes, or null: then the pages show dinars only. It is less important than the page, so nobody waits long for it, and
 * one answer serves everybody for a minute. "No rate" is asked again soon: each process of the site keeps its own answer, and the pages of one
 * visitor come from several of them. A service that does not answer changes nothing while the last rate is valid.
 */
export function euroRate(now = Date.now(), ask = () => api<EuroRate>('/euro-rate')): Promise<number | null> {
  if (!known || known.until <= now) {
    let timer: ReturnType<typeof setTimeout> | undefined;
    const late = new Promise<void>((resolve) => { timer = setTimeout(resolve, patience); });
    const answer = ask().then((rate) => { last = rate; }, () => undefined).finally(() => clearTimeout(timer));
    const mine: NonNullable<typeof known> = {
      until: now + keepFor,
      rate: Promise.race([answer, late]).then(() => {
        const rate = last.millimesPerEuro && Date.parse(last.validUntil ?? '') > now ? last.millimesPerEuro : null;
        if (rate === null) mine.until = now + keepNothingFor;
        return rate;
      }),
    };
    known = mine;
  }
  return known.rate;
}

/** For tests. */
export const forgetEuroRate = () => { known = undefined; last = {}; };

// More and more visitors until it is too much, then calm: does it say "busy" cleanly, and does it recover alone?
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';
import { openPage, site } from './common.js';

const top = Number(__ENV.TOP || 300);
const broken = new Counter('answers_that_were_neither_ok_nor_busy');

export const options = {
  scenarios: {
    storm: { executor: 'ramping-arrival-rate', startRate: 20, timeUnit: '1s', preAllocatedVUs: 200, maxVUs: 1500,
      stages: [{ duration: '60s', target: top }, { duration: '20s', target: top }], exec: 'storm' },
    after: { executor: 'per-vu-iterations', vus: 1, iterations: 1, startTime: '105s', exec: 'after' },
  },
  thresholds: { 'checks{part:after}': ['rate==1'] },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
};

export function storm() {
  for (const answer of openPage(__VU * 100000 + __ITER)) {
    if (![200, 429, 503].includes(answer.status)) broken.add(1, { status: String(answer.status) });
  }
}

/** Fifteen seconds after the storm everything must be quick again, without a restart. */
export function after() {
  for (let i = 0; i < 20; i++) {
    const answer = http.get(`${site}/fr/activities`);
    check(answer, { 'works again': (r) => r.status === 200 && r.timings.duration < 1000 }, { part: 'after' });
    sleep(0.2);
  }
}

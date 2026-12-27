// An ordinary busy day: 40 pages opened every second for a minute. See README.md.
import { check } from 'k6';
import { openPage } from './common.js';

const rate = Number(__ENV.RATE || 40);

export const options = {
  scenarios: { visits: { executor: 'constant-arrival-rate', rate, timeUnit: '1s', duration: __ENV.DURATION || '60s', preAllocatedVUs: 100, maxVUs: 400 } },
  thresholds: {
    http_req_failed: ['rate<0.001'],
    http_req_duration: ['p(95)<500', 'p(99)<1500'],
    dropped_iterations: ['count<10'],
  },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
};

export default function () {
  for (const answer of openPage(__VU * 100000 + __ITER)) {
    if (!check(answer, { 'answered 200': (r) => r.status === 200 }) && __ITER < 5) console.error(`${answer.status} ${answer.error} ${answer.url}`);
  }
}

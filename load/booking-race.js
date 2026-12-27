// Everybody wants the last places at the same moment, through the real site: never one booking too many.
import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { site, visitor } from './common.js';

const data = JSON.parse(open('./data.json'));
const booked = new Counter('booked');
const full = new Counter('full');
const wrong = new Counter('wrong');

export const options = {
  scenarios: { race: { executor: 'per-vu-iterations', vus: data.travelers.length, iterations: 1, maxDuration: '60s' } },
  thresholds: { booked: [`count==${data.places}`], full: [`count==${data.travelers.length - data.places}`], wrong: ['count==0'], http_req_duration: ['p(95)<3000'] },
  summaryTrendStats: ['med', 'p(95)', 'max'],
};

export default function () {
  const me = data.travelers[__VU - 1];
  const answer = http.post(`${site}/api/v1/bookings`, JSON.stringify({
    scheduleId: data.session, adults: 1, children: 0, contactName: 'Essai de charge', contactPhone: '+216 20 000 000',
    totalAmount: 45500, cancellationPolicy: 'FLEXIBLE', language: 'fr',
  }), {
    headers: {
      ...visitor(__VU), 'Content-Type': 'application/json', 'X-XSRF-TOKEN': me.csrf, 'Idempotency-Key': `race-${data.session}-${__VU}`,
      Cookie: `__Host-ETX_SESSION=${me.session}; __Host-XSRF-TOKEN=${me.csrf}`,
    },
    responseCallback: http.expectedStatuses(201, 409),
  });
  const code = answer.status === 409 ? answer.json('code') : '';
  if (answer.status === 201) booked.add(1);
  else if (code === 'SCHEDULE_SOLD_OUT') full.add(1);
  else { wrong.add(1); console.error(`${answer.status} ${answer.body}`); }
  check(answer, { 'booked or full': (r) => r.status === 201 || code === 'SCHEDULE_SOLD_OUT' });
}

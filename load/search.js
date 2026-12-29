// Searches among thousands of activities, after many-activities.sql: words, regions, a position, trips with nights, and all points of the map. See README.md.
import http from 'k6/http';
import exec from 'k6/execution';
import { check } from 'k6';
import { site, visitor } from './common.js';

export const options = {
  scenarios: { searches: { executor: 'constant-arrival-rate', rate: Number(__ENV.RATE || 30), timeUnit: '1s', duration: __ENV.DURATION || '60s', preAllocatedVUs: 50, maxVUs: 300 } },
  thresholds: {
    http_req_failed: ['rate<0.001'],
    http_req_duration: ['p(95)<800', 'p(99)<2000'],
    dropped_iterations: ['count<10'],
    checks: ['rate>0.999'],
  },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
};

const words = ['kayak', 'cap bon', 'randonnee tozeur', 'kayakk', 'تونس', 'zzzz'];

/** The numbers make every question a new one: an answer from a moment ago would prove nothing. */
export function setup() {
  const regions = http.get(`${site}/api/v1/regions`, { headers: visitor(1) }).json();
  if (regions.length < 7) throw new Error('Run many-activities.sql first');
  return regions.map(({ id }) => id);
}

export default function (regions) {
  // One count for all visitors. With a count each, they would all open the map in the same second.
  const number = exec.scenario.iterationInTest;
  const turn = Math.floor(number / 3);
  const position = `${(33 + (number % 400) / 100).toFixed(2)},${(8 + (number % 250) / 100).toFixed(2)}`;
  const kinds = [
    ['words', `?q=${encodeURIComponent(words[turn % words.length])}&maxPrice=${100000 + number % 1000}`],
    ['region', `?regionId=${regions[turn % regions.length]}&page=${number % 5}`],
    ['near', `?withinKm=${10 + number % 190}`, { 'X-Visitor-Position': position }],
    ['nights', `?withNights=true&maxPrice=${150000 + number % 1000}`],
    ['points', `/positions?maxPrice=${200000 + number % 1000}`],
  ];
  // The map and the trips with nights are opened less often than the list.
  const [name, query, headers] = kinds[number % 10 === 0 ? 4 : number % 10 === 5 ? 3 : number % 3];
  const answer = http.get(`${site}/api/v1/activities${query}`, { headers: { ...visitor(number), 'Accept-Encoding': 'gzip', ...headers }, tags: { name } });
  check(answer, { 'answered 200': (r) => r.status === 200 });
}

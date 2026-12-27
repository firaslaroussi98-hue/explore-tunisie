// Stops one part of the system at a time and looks at what people see. See README.md.
//   node load/failures.mjs [part …]          with load/data.json from the preparation
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';

const site = process.env.SITE ?? 'http://localhost:8080';
const project = process.env.COMPOSE_PROJECT ?? 'explore-tunisia';
const { session, travelers } = JSON.parse(readFileSync(new URL('data.json', import.meta.url)));
let next = travelers.length - 1;
const problems = [];

function docker(action, part) {
  execFileSync('docker', [action, ...(action === 'stop' ? ['-t', '5'] : []), `${project}-${part}-1`], { stdio: 'ignore' });
}

/** @returns {Promise<{status: number, body: any, ms: number}>} status 0: no answer in 15 seconds */
async function call(path, { method = 'GET', body, as, headers = {} } = {}) {
  const start = Date.now();
  try {
    const answer = await fetch(site + path, {
      method, redirect: 'manual', signal: AbortSignal.timeout(15_000), body: body === undefined ? undefined : JSON.stringify(body),
      headers: { ...(body === undefined ? {} : { 'Content-Type': 'application/json' }), ...headers,
        ...(as ? { Cookie: `__Host-ETX_SESSION=${as.session}; __Host-XSRF-TOKEN=${as.csrf}`, 'X-XSRF-TOKEN': as.csrf } : {}) },
    });
    const text = await answer.text();
    let parsed = text;
    try { parsed = JSON.parse(text); } catch { /* a page */ }
    return { status: answer.status, body: parsed, ms: Date.now() - start };
  } catch {
    return { status: 0, body: '', ms: Date.now() - start };
  }
}

function expect(what, answer, ...allowed) {
  const good = allowed.includes(answer.status) && answer.ms < 12_000;
  console.log(`  ${good ? 'ok ' : 'BAD'} ${what}: ${answer.status} ${answer.body?.code ?? ''} in ${answer.ms} ms`);
  if (!good) problems.push(`${what}: ${answer.status}, expected ${allowed.join(' or ')}`);
  return answer;
}

/** Until it is as expected, for two minutes at most. */
async function soon(what, ask, status = 200) {
  const start = Date.now();
  let answer;
  do {
    answer = await ask().catch(() => ({ status: 0 })); // the storage itself may still refuse the file
    if (answer.status === status) break;
    await new Promise((resolve) => setTimeout(resolve, 1000));
  } while (Date.now() - start < 120_000);
  console.log(`  ${answer.status === status ? 'ok ' : 'BAD'} ${what} after ${Math.round((Date.now() - start) / 1000)} s`);
  if (answer.status !== status) problems.push(`${what}: still ${answer.status} after two minutes`);
  return answer;
}

const page = () => call('/fr/activities');
const list = () => call('/api/v1/activities?size=1');
const mine = (as) => call('/api/v1/me/bookings', { as });
const book = (as) => call('/api/v1/bookings', { method: 'POST', as, headers: { 'Idempotency-Key': crypto.randomUUID() }, body: {
  scheduleId: session, adults: 1, children: 0, contactName: 'Essai de panne', contactPhone: '+216 20 000 000', totalAmount: 45500, cancellationPolicy: 'FLEXIBLE', language: 'fr' } });

const application = '/api/v1/me/provider-application';
async function startUpload(as) {
  const draft = await call(application, { method: 'PUT', as, body: { businessName: 'Panne', contactEmail: 'contact@example.test', phone: '+216 20 000 000', address: 'Tunis', registrationNumber: '0000000A', description: '', offersSeaActivities: false } });
  const file = Buffer.from('%PDF-1.7 test document');
  const upload = await call(`${application}/documents`, { method: 'POST', as, body: { type: 'IDENTITY', contentType: 'application/pdf', sizeBytes: file.length } });
  if (upload.status !== 201) throw new Error(`no upload: the application answers ${draft.status}, the document ${upload.status} ${upload.body?.code ?? ''}`);
  return { file, upload, send: () => fetch(upload.body.url, { method: 'PUT', headers: upload.body.headers, body: file }),
    complete: () => call(`${application}/documents/${upload.body.document.id}/complete`, { method: 'POST', as }) };
}

/** What happens while the part is stopped; it returns what must be true afterwards. */
const parts = {
  async valkey(person) {
    expect('a page without a login', await page(), 200, 503);
    expect('own bookings', await mine(person), 401, 503);
    // Sessions live only there: everybody signs in again.
    return async () => { await soon('pages', page); };
  },
  async kafka(person) {
    const booking = expect('a booking', await book(person), 201);
    return () => soon('its payment is ready', () => call(`/api/v1/payments/by-booking/${booking.body.id}`, { as: person }));
  },
  async postgres(person) {
    expect('a page', await page(), 200, 503);
    expect('the list', await list(), 503);
    expect('a booking', await book(person), 503);
    return async () => { await soon('the list', list); await soon('own bookings', () => mine(person)); };
  },
  async keycloak(person) {
    expect('a page', await page(), 200);
    expect('own bookings of somebody signed in', await mine(person), 200);
    // Our own answer comes at once. The page of Keycloak itself says that it is back.
    return () => soon('the login', async () => {
      const login = await fetch(`${site}/login?returnTo=/fr`, { signal: AbortSignal.timeout(15_000) });
      return { status: login.url.includes('/realms/') ? login.status : 0 };
    });
  },
  async scanner(person) {
    const { send, complete } = await startUpload(person);
    await send();
    const answer = expect('a document', await complete(), 503);
    if (answer.body.code !== 'SCANNER_UNAVAILABLE') problems.push('the scanner is not named');
    return () => soon('the same document is accepted', complete);
  },
  async storage(person) {
    expect('a page', await page(), 200);
    expect('a booking', await book(person), 201);
    return async () => { await soon('an upload', async () => { const { send, complete } = await startUpload(person); await send(); return complete(); }); };
  },
  async images() {
    expect('a page', await page(), 200);
    return () => soon('pages', page);
  },
  async mailpit(person) {
    expect('a booking', await book(person), 201);
    return () => soon('pages', page);
  },
  'catalog-service': async (person) => {
    expect('a page', await page(), 200, 503);
    expect('the list', await list(), 503);
    expect('own bookings', await mine(person), 200);
    return () => soon('the list', list);
  },
  'booking-service': async (person) => {
    expect('the list', await list(), 200);
    expect('own bookings', await mine(person), 503);
    return () => soon('own bookings', () => mine(person));
  },
  'payment-service': async (person) => {
    const booking = expect('a booking', await book(person), 201);
    return () => soon('its payment is ready', () => call(`/api/v1/payments/by-booking/${booking.body.id}`, { as: person }));
  },
  'identity-service': async (person) => {
    expect('a page', await page(), 200);
    expect('a booking', await book(person), 201);
    return () => soon('own profile', () => call('/api/v1/users/register', { method: 'POST', as: person, body: {} }), 201);
  },
  'review-service': async () => {
    expect('a page', await page(), 200);
    return () => soon('pages', page);
  },
  'notification-service': async (person) => {
    expect('a booking', await book(person), 201);
    return () => soon('own messages', () => call('/api/v1/notifications?audience=TRAVELER', { as: person }));
  },
  web: async () => {
    expect('a page', await page(), 503);
    expect('the list', await list(), 200);
    return () => soon('pages', page);
  },
};

// Valkey comes last: it takes the logins with it.
const wanted = process.argv.slice(2);
const order = (wanted.length ? wanted : Object.keys(parts)).sort((a, b) => Number(a === 'valkey') - Number(b === 'valkey'));
for (const part of order) {
  const person = travelers[next--];
  await mine(person); // a fresh token
  console.log(`${part} stops`);
  docker('stop', part);
  let afterwards;
  try {
    afterwards = await parts[part](person);
  } catch (error) {
    problems.push(`${part}: ${error}`);
  } finally {
    docker('start', part);
  }
  console.log(`${part} starts`);
  await afterwards?.();
}
if (problems.length) {
  console.error(`\n${problems.length} problems:\n${problems.map((problem) => (process.env.CI ? '::error::' : '') + problem).join('\n')}`);
  process.exit(1);
}
console.log('\nEverything was as it should be.');

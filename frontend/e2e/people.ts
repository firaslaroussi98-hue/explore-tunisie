import { createHmac } from 'node:crypto';
import AxeBuilder from '@axe-core/playwright';
import { expect, type Page } from '@playwright/test';

const keycloak = process.env.E2E_KEYCLOAK_URL ?? 'http://localhost:8081';
const password = 'Dev-password-1';

async function admin(path: string, init: { method?: string; body?: unknown } = {}): Promise<Response> {
  const login = await fetch(`${keycloak}/realms/master/protocol/openid-connect/token`, {
    method: 'POST',
    body: new URLSearchParams({
      grant_type: 'password', client_id: 'admin-cli',
      username: process.env.KEYCLOAK_ADMIN ?? 'admin', password: process.env.KEYCLOAK_ADMIN_PASSWORD ?? 'admin',
    }),
  });
  const { access_token: token } = await login.json() as { access_token: string };
  const response = await fetch(`${keycloak}/admin/realms/explore-tunisia${path}`, {
    method: init.method ?? 'GET',
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
    body: init.body === undefined ? undefined : JSON.stringify(init.body),
  });
  if (!response.ok) throw new Error(`Keycloak answered ${response.status} for ${path}`);
  return response;
}

/** A new person for each test, so that tests never depend on what an earlier run left behind. */
export async function newPerson(role?: string): Promise<string> {
  const email = `e2e-${crypto.randomUUID()}@example.test`;
  const created = await admin('/users', {
    method: 'POST',
    body: {
      username: email, email, emailVerified: true, enabled: true, firstName: 'Amel', lastName: 'Test',
      credentials: [{ type: 'password', value: password, temporary: false }],
    },
  });
  if (role) {
    const roles = [await (await admin(`/roles/${role}`)).json()];
    await admin(`${new URL(created.headers.get('Location')!).pathname.replace('/admin/realms/explore-tunisia', '')}/role-mappings/realm`,
      { method: 'POST', body: roles });
  }
  return email;
}

export async function signIn(page: Page, username: string, secret = password) {
  await page.locator('#username').fill(username);
  await page.locator('#password').fill(secret);
  await page.locator('#kc-login, button[type=submit]').first().click();
}

/** What an authenticator app does at the first login of a staff member. */
export async function setUpSecondFactor(page: Page) {
  await page.locator('#mode-manual').click();
  const secret = (await page.locator('#kc-totp-secret-key').innerText()).replaceAll(' ', '');
  await page.locator('#totp').fill(oneTimeCode(secret));
  await page.locator('#saveTOTPBtn').click();
  await expect(page.locator('#saveTOTPBtn')).toHaveCount(0);
}

function oneTimeCode(base32: string): string {
  const bits = [...base32].map((char) => 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'.indexOf(char).toString(2).padStart(5, '0')).join('');
  const key = Buffer.from(bits.match(/.{8}/g)!.map((byte) => parseInt(byte, 2)));
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(Math.floor(Date.now() / 30_000)));
  const hash = createHmac('sha1', key).update(counter).digest();
  const number = hash.readUInt32BE(hash[19]! & 15) & 0x7fffffff;
  return String(number % 1_000_000).padStart(6, '0');
}

/** Waits for an email in Mailpit, which catches them all, and gives its text. */
export async function mailTo(address: string, subject: string): Promise<string> {
  const mailpit = process.env.E2E_MAILPIT_URL ?? 'http://localhost:8025';
  let id = '';
  await expect.poll(async () => {
    const found = await (await fetch(`${mailpit}/api/v1/search?query=${encodeURIComponent(`to:"${address}"`)}`)).json() as { messages: { ID: string; Subject: string }[] };
    const mails = found.messages.filter((message) => message.Subject.startsWith(subject));
    id = mails[0]?.ID ?? '';
    return mails.length;
  }, { message: `"${subject}" by email, once`, timeout: 30_000 }).toBe(1);
  return (await (await fetch(`${mailpit}/api/v1/message/${id}`)).json() as { Text: string }).Text;
}

/** A real photo, drawn by the browser. */
export async function photo(page: Page, color: string) {
  const data = await page.evaluate((fill) => {
    const canvas = document.createElement('canvas');
    canvas.width = 1200;
    canvas.height = 900;
    const context = canvas.getContext('2d')!;
    context.fillStyle = fill;
    context.fillRect(0, 0, 1200, 900);
    return canvas.toDataURL('image/jpeg').split(',')[1]!;
  }, color);
  return { name: `${color}.jpg`, mimeType: 'image/jpeg', buffer: Buffer.from(data, 'base64') };
}

/** A write through the gateway with the login of this page. */
export async function send<T>(page: Page, method: 'POST' | 'PUT', path: string, data?: unknown, headers: Record<string, string> = {}): Promise<T> {
  const csrf = (await page.context().cookies()).find((cookie) => cookie.name === 'XSRF-TOKEN')!.value;
  const response = await page.request.fetch(`/api/v1${path}`, { method, data, headers: { ...headers, 'X-XSRF-TOKEN': csrf } });
  expect(response.ok(), `${method} ${path}: ${response.status()} ${await response.text()}`).toBe(true);
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** An activity of the provider signed in on `provider`, approved by the moderator signed in on `staff`. activity.spec.ts tests the screens for this. */
export async function publishActivity(provider: Page, staff: Page, title: string, cancellationPolicy = 'FLEXIBLE'): Promise<string> {
  const [categories, destinations] = await Promise.all(['categories', 'destinations'].map(async (name) =>
    await (await provider.request.get(`/api/v1/${name}`)).json() as { id: string }[]));
  const text = { title, summary: 'Deux heures en mer.', description: 'Départ du port.', meetingPoint: 'Le port' };
  const content = {
    categoryId: categories![0]!.id, destinationId: destinations![0]!.id, durationMinutes: 120, minParticipants: 1, maxParticipants: 8,
    priceAmount: 45_500, cancellationPolicy, languages: ['FR'], originalLanguage: 'FR', texts: { FR: text }, photos: [] as string[],
  };
  const draft = await send<{ id: string; version: number }>(provider, 'POST', '/provider/activities', content);
  const path = `/provider/activities/${draft.id}`;
  const { mimeType, buffer } = await photo(provider, 'teal');
  const upload = await send<{ id: string; url: string; headers: Record<string, string> }>(provider, 'POST', `${path}/photos`, { contentType: mimeType, sizeBytes: buffer.length });
  await fetch(upload.url, { method: 'PUT', headers: upload.headers, body: new Uint8Array(buffer) });
  await send(provider, 'POST', `${path}/photos/${upload.id}/complete`);
  const saved = await send<{ version: number }>(provider, 'PUT', path, { ...content, photos: [upload.id], version: draft.version });
  const sent = await send<{ version: number }>(provider, 'POST', `${path}/submit-review`, { version: saved.version });
  await send(staff, 'POST', `/admin/activities/${draft.id}/publish`, { version: sent.version });
  return draft.id;
}

/** One date of an activity that was just published: booking-service hears of it a moment later. */
export async function openSession(provider: Page, activity: string, day: string, capacity: number): Promise<string> {
  let id = '';
  await expect(async () => {
    [{ id }] = await send<[{ id: string }]>(provider, 'POST', `/provider/activities/${activity}/schedules`, { startAt: `${day}T09:30:00`, capacity, repeatWeeks: 0 });
  }).toPass({ timeout: 30_000 });
  return id;
}

export async function expectAccessible(page: Page) {
  await expect(page.getByRole('main').getByText(/^(Chargement|Loading|جارٍ التحميل)…$/)).toHaveCount(0);
  expect((await new AxeBuilder({ page }).analyze()).violations).toEqual([]);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), 'no sideways scrolling').toBe(true);
}

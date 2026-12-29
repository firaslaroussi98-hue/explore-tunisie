import { execFileSync } from 'node:child_process';
import { createHmac } from 'node:crypto';
import AxeBuilder from '@axe-core/playwright';
import { expect, type Locator, type Page } from '@playwright/test';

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

/** The day in Tunisia, a number of days from now. */
export function tunisianDay(days = 0): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Africa/Tunis' }).format(Date.now() + days * 86_400_000);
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

/** A new member of the team on `page`, which ends at `path`. */
export async function signInAsStaff(page: Page, role: string, path: string): Promise<Page> {
  await page.goto(path);
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, await newPerson(role));
  await setUpSecondFactor(page);
  await expect(page).toHaveURL(new RegExp(`${path}$`));
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  return page;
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

/** Waits until Mailpit, which catches all emails, has exactly this many, and gives the text of one. */
export async function mailTo(address: string, subject: string, count = 1): Promise<string> {
  const mailpit = process.env.E2E_MAILPIT_URL ?? 'http://localhost:8025';
  let id = '';
  await expect.poll(async () => {
    const found = await (await fetch(`${mailpit}/api/v1/search?query=${encodeURIComponent(`to:"${address}"`)}`)).json() as { messages: { ID: string; Subject: string }[] };
    const mails = found.messages.filter((message) => message.Subject.startsWith(subject));
    id = mails[0]?.ID ?? '';
    return mails.length;
  }, { message: `"${subject}" by email`, timeout: 30_000 }).toBe(count);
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
  const csrf = (await page.context().cookies()).find((cookie) => cookie.name === '__Host-XSRF-TOKEN')!.value;
  const response = await page.request.fetch(`/api/v1${path}`, { method, data, headers: { ...headers, 'X-XSRF-TOKEN': csrf } });
  expect(response.ok(), `${method} ${path}: ${response.status()} ${await response.text()}`).toBe(true);
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/**
 * A new provider who applied and was approved, signed in on `page`. Unlike provider1, who only exists in Keycloak, the services know
 * who this is. backoffice.spec.ts tests the screens for this.
 */
export async function newProvider(page: Page, staff: Page): Promise<string> {
  const address = await newPerson();
  await page.goto('/backoffice/fr/application');
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, address);
  await expect(page.getByLabel('Nom de l’entreprise')).toBeVisible();
  const path = '/me/provider-application';
  await send(page, 'PUT', path, {
    businessName: `Voiles ${Date.now()}`, contactEmail: 'contact@example.test', phone: '+216 00 000 000', address: 'El Haouaria',
    registrationNumber: '0000000A', description: '', offersSeaActivities: false,
  });
  const pdf = new TextEncoder().encode('%PDF-1.7 test document');
  for (const type of ['IDENTITY', 'BUSINESS_REGISTRATION']) {
    const upload = await send<{ document: { id: string }; url: string; headers: Record<string, string> }>(page, 'POST', `${path}/documents`, { type, contentType: 'application/pdf', sizeBytes: pdf.length });
    await fetch(upload.url, { method: 'PUT', headers: upload.headers, body: pdf });
    await send(page, 'POST', `${path}/documents/${upload.document.id}/complete`);
  }
  const { id, version } = await send<{ id: string; version: number }>(page, 'POST', `${path}/submit`);
  await send(staff, 'POST', `/admin/provider-applications/${id}/approve`, { version });
  await signInAsProvider(page, address);
  return address;
}

/** The role reaches Keycloak a few seconds after the approval; the next login brings it. */
export async function signInAsProvider(page: Page, address: string) {
  await expect(async () => {
    await page.goto('/backoffice/fr');
    await page.getByRole('button', { name: 'Se déconnecter' }).first().click();
    await page.waitForURL(/^https?:\/\/[^/]+\/(fr|ar|en)/);
    await page.goto('/backoffice/fr');
    await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
    await signIn(page, address);
    await expect(page.getByRole('heading', { level: 1, name: 'Vue d’ensemble' })).toBeVisible({ timeout: 5_000 });
  }).toPass({ timeout: 45_000 });
}

/** An activity of the provider signed in on `provider`, approved by the moderator signed in on `staff`. activity.spec.ts tests the screens for this. */
export async function publishActivity(provider: Page, staff: Page, title: string, cancellationPolicy = 'FLEXIBLE', maxParticipants = 8): Promise<string> {
  const [categories, destinations] = await Promise.all(['categories', 'destinations'].map(async (name) =>
    await (await provider.request.get(`/api/v1/${name}`)).json() as { id: string }[]));
  const text = { title, summary: 'Deux heures en mer.', description: 'Départ du port.', meetingPoint: 'Le port' };
  const content = {
    categoryId: categories![0]!.id, destinationId: destinations![0]!.id, durationMinutes: 120, minParticipants: 1, maxParticipants,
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

/** Nobody can book an outing that is over, so this one is moved two days back once it is paid. */
export function letTimePass(session: string) {
  expect(session).toMatch(/^[0-9a-f-]{36}$/);
  execFileSync('docker', ['exec', process.env.E2E_POSTGRES ?? 'explore-tunisia-postgres-1', 'psql', '-U', 'etx_admin', '-d', 'booking_db', '-v', 'ON_ERROR_STOP=1', '-c', `
    UPDATE activity_schedule SET start_at = now() - interval '50 hours', end_at = now() - interval '48 hours', booking_closes_at = now() - interval '62 hours' WHERE id = '${session}';
    UPDATE booking SET session_start_at = now() - interval '50 hours', session_end_at = now() - interval '48 hours' WHERE schedule_id = '${session}'`]);
}

/** What was just changed. The public pages share their answers for a second, so the first look may still be the old one. */
export async function expectOnSite(page: Page, text: Locator, count = 1) {
  await expect(async () => {
    await page.reload();
    await expect(text).toHaveCount(count, { timeout: 1_000 });
  }).toPass({ timeout: 20_000 });
}

export async function expectGone(page: Page, address: string) {
  await expect.poll(async () => (await page.request.get(address)).status(), { timeout: 10_000 }).toBe(404);
}

export async function expectAccessible(page: Page) {
  await expect(page.getByRole('main').getByText(/^(Chargement|Loading|جارٍ التحميل)…$/)).toHaveCount(0);
  expect((await new AxeBuilder({ page }).analyze()).violations).toEqual([]);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), 'no sideways scrolling').toBe(true);
}

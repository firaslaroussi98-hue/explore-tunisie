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

export async function expectAccessible(page: Page) {
  await expect(page.getByRole('main').getByText(/^(Chargement|Loading|جارٍ التحميل)…$/)).toHaveCount(0);
  expect((await new AxeBuilder({ page }).analyze()).violations).toEqual([]);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), 'no sideways scrolling').toBe(true);
}

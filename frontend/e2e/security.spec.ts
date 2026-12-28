import { expect, test, type Page } from '@playwright/test';
import { newPerson, signIn, signInAsStaff } from './people';

/** Everything that the browser refused because of the rules of the page, collected before any script runs. */
async function watch(page: Page): Promise<string[]> {
  const refused: string[] = [];
  await page.exposeFunction('refused', (what: string) => refused.push(what));
  await page.addInitScript(() => document.addEventListener('securitypolicyviolation', (event) =>
    (window as unknown as { refused: (what: string) => void }).refused(`${location.pathname}: ${event.violatedDirective} ${event.blockedURI} ${event.sample}`)));
  return refused;
}

test('the pages of the public site work under strict browser rules', async ({ page }) => {
  const refused = await watch(page);
  for (const path of ['/fr', '/ar', '/en/activities', '/en/activities?map=1', '/fr/bookings', '/fr/account', '/fr/nothing-here']) {
    const response = (await page.goto(path))!;
    const policy = response.headers()['content-security-policy'] ?? '';
    expect(policy, path).toContain("default-src 'none'");
    expect(policy.match(/script-src [^;]*/)?.[0], path).toMatch(/^script-src 'self' 'nonce-[\w+/=-]{20,}'$/);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    if (path.endsWith('map=1')) await expect(page.locator('[data-map=ready]')).toBeVisible({ timeout: 20_000 });
    await page.waitForLoadState('networkidle');
  }
  expect(refused).toEqual([]);

  const numbers = await Promise.all([1, 2].map(async () =>
    (await page.request.get('/fr')).headers()['content-security-policy']!.match(/nonce-([^']+)/)![1]));
  expect(numbers[0], 'a new number for each page').not.toBe(numbers[1]);
});

test('the pages of the back office work under strict browser rules', async ({ page }) => {
  const refused = await watch(page);
  await signInAsStaff(page, 'ADMIN', '/backoffice/fr/admin/failures');
  for (const path of ['/backoffice/fr', '/backoffice/ar', '/backoffice/fr/staff/applications', '/backoffice/fr/admin/audit']) {
    const policy = (await page.goto(path))!.headers()['content-security-policy'] ?? '';
    expect(policy.match(/script-src [^;]*/)?.[0], path).toBe("script-src 'self'");
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await page.waitForLoadState('networkidle');
  }
  expect(refused).toEqual([]);
});

test('an injected script does not run', async ({ page }) => {
  await page.goto('/fr');
  await page.evaluate(() => {
    const script = document.createElement('script');
    script.textContent = 'window.injected = true';
    document.body.append(script);
    document.body.insertAdjacentHTML('beforeend', '<img src="/nothing" onerror="window.injected = true">');
  });
  await page.waitForTimeout(500);
  expect(await page.evaluate(() => (window as unknown as { injected?: boolean }).injected)).toBeUndefined();
});

test('no other site can show ours in a frame, and answers say nothing about the server', async ({ request }) => {
  for (const path of ['/fr', '/backoffice/fr', '/api/v1/destinations']) {
    const headers = (await request.get(path)).headers();
    expect(headers['content-security-policy'], path).toContain("frame-ancestors 'none'");
    expect(headers['x-content-type-options'], path).toBe('nosniff');
    expect(headers['referrer-policy'], path).toBe('same-origin');
    expect(Object.keys(headers), path).not.toContain('x-powered-by');
    expect(headers.server ?? '', path).not.toMatch(/\d/);
  }
});

test('only the public site may ask where somebody is', async ({ request }) => {
  const rule = async (path: string) => (await request.get(path)).headers()['permissions-policy'];
  expect(await rule('/fr/activities')).toContain('geolocation=(self)');
  expect(await rule('/fr/activities')).toContain('camera=()');
  for (const path of ['/backoffice/fr', '/api/v1/destinations']) expect(await rule(path), path).toContain('geolocation=()');
});

test('a session that is gone asks the visitor to sign in again', async ({ page }) => {
  await page.goto('/fr/bookings');
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, await newPerson());
  await expect(page.getByText('Vous n’avez pas encore de réservation.')).toBeVisible();
  await page.context().clearCookies({ name: '__Host-ETX_SESSION' });
  await page.reload();
  await expect(page.getByRole('main').getByRole('link', { name: 'Se connecter' })).toBeVisible();
});

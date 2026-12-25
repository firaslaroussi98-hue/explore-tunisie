import { expect, test, type Page } from '@playwright/test';

async function signIn(page: Page, username: string) {
  await page.getByRole('link', { name: 'Sign in' }).click();
  await page.locator('#username').fill(username);
  await page.locator('#password').fill('dev-password');
  await page.locator('#kc-login, button[type=submit]').first().click();
}

test('a provider reaches their own lists and sees what is not built', async ({ page }) => {
  await page.goto('/provider/');
  await signIn(page, 'provider1');
  await expect(page).toHaveURL('/provider/activities');
  await expect(page.getByRole('heading', { level: 1, name: 'Activities' })).toBeVisible();
  await expect(page.getByRole('main').getByRole('alert')).toHaveCount(0);

  // A write goes through the gateway with the session cookie and the CSRF token; the draft then shows up.
  const [categories, destinations] = await Promise.all(['categories', 'destinations'].map(
    async (path) => (await page.request.get(`/api/v1/${path}`)).json() as Promise<{ id: string }[]>));
  const slug = `test-draft-${Date.now()}`;
  const draft = { slug, categoryId: categories![0]!.id, destinationId: destinations![0]!.id };
  expect((await page.request.post('/api/v1/provider/activities', { data: draft })).status()).toBe(403);
  const csrf = (await page.context().cookies()).find((cookie) => cookie.name === 'XSRF-TOKEN')!.value;
  const created = await page.request.post('/api/v1/provider/activities', { data: draft, headers: { 'X-XSRF-TOKEN': csrf } });
  expect(created.status()).toBe(201);
  await page.reload();
  await expect(page.getByRole('cell', { name: slug })).toBeVisible();

  await page.getByRole('link', { name: 'Bookings' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Bookings' })).toBeVisible();
  await expect(page.getByRole('main').getByRole('alert')).toHaveCount(0);

  await page.getByRole('link', { name: /Dashboard/ }).click();
  await expect(page.getByRole('alert')).toContainText('Not built yet');

  await page.getByRole('button', { name: 'Sign out' }).click();
  await page.goto('/provider/');
  await expect(page.getByRole('link', { name: 'Sign in' })).toBeVisible();
});

test('a traveler is kept out of both portals and the staff API', async ({ page }) => {
  await page.goto('/admin/');
  await signIn(page, 'traveler1');
  await expect(page.getByText('no access to this portal')).toBeVisible();
  await page.goto('/provider/');
  await expect(page.getByText('no access to this portal')).toBeVisible();
  for (const path of ['/api/v1/admin/reviews/pending', '/api/v1/provider/activities', '/api/v1/admin/refunds']) {
    expect((await page.request.get(path)).status(), path).toBe(403);
  }
});

import { expect, test, type Page } from '@playwright/test';

/** The browser answers only when the test says so, like a visitor who thinks about the question. */
async function slowPosition(page: Page) {
  await page.addInitScript(() => {
    navigator.geolocation.getCurrentPosition = (found) => {
      addEventListener('test-position', () => found({ coords: { latitude: 36.847512, longitude: 11.093891 } } as GeolocationPosition));
    };
  });
  return () => page.evaluate(() => { dispatchEvent(new Event('test-position')); });
}

test('a filter chosen while the position is looked for stays', async ({ page }) => {
  const answer = await slowPosition(page);
  await page.goto('/fr/activities');
  await page.waitForLoadState('networkidle');
  await page.getByRole('button', { name: 'Près de moi' }).click();
  await page.getByLabel('Prix par personne').filter({ visible: true }).selectOption('30');
  await expect(page).toHaveURL(/price=30/);
  await answer();
  await expect(page).toHaveURL(/near=50/);
  await expect(page).toHaveURL(/price=30/);
});

test('a position that comes after the visitor left changes nothing', async ({ page }) => {
  const answer = await slowPosition(page);
  await page.goto('/fr/activities');
  await page.waitForLoadState('networkidle');
  await page.getByRole('button', { name: 'Près de moi' }).click();
  await page.getByRole('contentinfo').getByRole('link', { name: 'Contact' }).click();
  await expect(page).toHaveURL('/fr/contact');
  await answer();
  await page.waitForTimeout(1_000);
  await expect(page).toHaveURL('/fr/contact');
});

test('a position that comes in the moment the visitor leaves changes nothing', async ({ page }) => {
  await slowPosition(page);
  await page.goto('/fr/activities');
  await page.waitForLoadState('networkidle');
  // The address is already the new one, and the button of the old page is still there.
  await page.evaluate(() => {
    const push = history.pushState.bind(history);
    history.pushState = (...change) => { push(...change); dispatchEvent(new Event('test-position')); };
  });
  await page.getByRole('button', { name: 'Près de moi' }).click();
  await page.getByRole('contentinfo').getByRole('link', { name: 'Contact' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Contact' })).toBeVisible();
  await page.waitForTimeout(500);
  await expect(page).toHaveURL('/fr/contact');
});

test('a map that could not be loaded can be tried again', async ({ page }) => {
  let broken = true;
  await page.route('**/activities/positions?*', (route) => broken ? route.abort() : route.continue());
  await page.goto('/fr/activities?map=1');
  const map = page.getByRole('region', { name: 'Carte des activités' });
  const retry = map.getByRole('button', { name: 'Réessayer' });
  await expect(retry).toBeVisible({ timeout: 20_000 });
  broken = false;
  await retry.click();
  await expect(map.locator('[data-map=ready]')).toBeVisible({ timeout: 25_000 });
});

test('a map without its worker says that it failed', async ({ page }) => {
  await page.clock.install();
  await page.route('**/maplibre-gl-worker*', (route) => route.abort());
  await page.goto('/fr/activities?map=1');
  const map = page.getByRole('region', { name: 'Carte des activités' });
  await expect(map.locator('canvas')).toBeAttached({ timeout: 20_000 });
  await page.clock.runFor(50_000);
  await expect(map.getByRole('button', { name: 'Réessayer' })).toBeVisible();
});

test('what a visitor fills in before the scripts have started stays', async ({ page }) => {
  let start = () => {};
  const scripts = new Promise<void>((resolve) => { start = resolve; });
  await page.route('**/*.js', async (route) => { await scripts; await route.continue(); });
  await page.goto('/fr/activities', { waitUntil: 'commit' });
  await page.getByRole('main').getByRole('searchbox').fill('kayak');
  await page.getByLabel('Prix par personne').selectOption('30');
  start();
  await expect(page).toHaveURL(/q=kayak.*price=30/);
  await expect(page.getByLabel('Prix par personne')).toHaveValue('30');
});

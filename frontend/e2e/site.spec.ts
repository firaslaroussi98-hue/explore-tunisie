import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

const destination = {
  fr: { dir: 'ltr', name: 'El Haouaria', text: 'À la pointe du Cap Bon', section: 'Activités sur place' },
  ar: { dir: 'rtl', name: 'الهوارية', text: 'في أقصى الوطن القبلي', section: 'الأنشطة في المكان' },
  en: { dir: 'ltr', name: 'El Haouaria', text: 'At the tip of Cap Bon', section: 'Activities here' },
};

async function expectSoundLayout(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  expect(overflow, 'horizontal scrolling').toBeLessThanOrEqual(0);
  const covered = await page.evaluate(() => document.querySelector('header')!.getBoundingClientRect().bottom - document.querySelector('h1')!.getBoundingClientRect().top);
  expect(covered, 'title under the site header').toBeLessThanOrEqual(0);
  const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa']).analyze();
  expect(violations.map((violation) => `${violation.id}: ${violation.nodes[0]?.html}`)).toEqual([]);
}

for (const [language, expected] of Object.entries(destination)) {
  test(`El Haouaria in ${language}`, async ({ page }, info) => {
    const errors: string[] = [];
    page.on('console', (message) => { if (message.type() === 'error') errors.push(message.text()); });
    page.on('pageerror', (error) => errors.push(error.message));

    await page.goto(`/${language}/destinations/el-haouaria`);
    await expect(page.locator('html')).toHaveAttribute('dir', expected.dir);
    await expect(page.locator('html')).toHaveAttribute('lang', language);
    await expect(page.getByRole('heading', { level: 1, name: expected.name })).toBeVisible();
    await expect(page.getByRole('heading', { level: 2, name: expected.section })).toBeVisible();
    await expect(page.locator('link[rel=alternate]')).toHaveCount(3);
    await page.waitForLoadState('networkidle');
    await page.screenshot({ path: info.outputPath(`destination-${language}.png`), fullPage: true });
    await expectSoundLayout(page);
    expect(errors).toEqual([]);
  });

  test(`the server renders the text in ${language}`, async ({ request }) => {
    const html = await (await request.get(`/${language}/destinations/el-haouaria`)).text();
    expect(html).toContain(expected.text);
  });
}

for (const path of ['/fr', '/ar', '/fr/activities', '/ar/activities', '/ar/activities?map=1&date=2099-01-01', '/fr/categories/hiking', '/ar/categories/hiking',
  '/fr/credits', '/ar/credits', '/fr/contact', '/ar/contact', '/fr/terms', '/ar/terms', '/fr/privacy', '/ar/privacy', '/fr/bookings', '/ar/bookings']) {
  test(`${path} has a sound layout`, async ({ page }, info) => {
    await page.goto(path);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await page.waitForLoadState('networkidle');
    await page.screenshot({ path: info.outputPath('page.png'), fullPage: true });
    await expectSoundLayout(page);
  });
}

test('the terms show the cancellation rules of the service, and the contact page has an address to write to', async ({ page }) => {
  await page.goto('/fr/terms');
  await expect(page.getByText(/^Remboursement complet jusqu’à 24\sheures avant/)).toBeVisible();
  await expect(page.getByText(/^Remboursement de 50 % jusqu’à 7\sjours avant/)).toBeVisible();
  await page.goto('/ar/contact');
  await expect(page.getByRole('main').locator('a[href^="mailto:"]')).toBeVisible();
});

test('the language switch keeps the page', async ({ page }) => {
  await page.goto('/fr/destinations/el-haouaria');
  await page.getByRole('link', { name: 'العربية' }).click();
  await expect(page).toHaveURL('/ar/destinations/el-haouaria');
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
});

test('search engines find every page', async ({ request }) => {
  const robots = await (await request.get('/robots.txt')).text();
  const address = new URL(/Sitemap: (.*)/.exec(robots)![1]!);
  const sitemap = await request.get(address.pathname);
  expect(sitemap.headers()['content-type']).toContain('xml');
  const pages = [...(await sitemap.text()).matchAll(/<loc>([^<]*)/g)].map(([, page]) => new URL(page!).pathname);
  expect(pages).toContain('/ar/destinations/el-haouaria');
  for (const path of pages.slice(0, 12)) expect((await request.get(path)).status(), path).toBe(200);
  const html = await (await request.get('/fr/destinations/el-haouaria')).text();
  const data = JSON.parse(/<script type="application\/ld\+json">(.*?)<\/script>/s.exec(html)![1]!) as { '@type': string };
  expect(data['@type']).toBe('TouristDestination');
});

test('unknown pages, destinations and languages are 404', async ({ request, page }) => {
  for (const path of ['/fr/nothing', '/fr/destinations/nothing', '/de', '/fr/activities/not-an-id', '/fr/categories/nothing', '/fr/regions/nothing']) {
    expect((await request.get(path)).status(), path).toBe(404);
  }
  await page.goto('/ar/nothing');
  await expect(page.getByRole('heading', { level: 1, name: 'هذه الصفحة غير موجودة' })).toBeVisible();
});

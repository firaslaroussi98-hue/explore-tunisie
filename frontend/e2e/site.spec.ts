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

test('the main pages have a sound layout', async ({ page }, info) => {
  for (const path of ['/fr', '/ar', '/ar/activities', '/fr/bookings']) {
    await page.goto(path);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await page.waitForLoadState('networkidle');
    await page.screenshot({ path: info.outputPath(`page${path.replaceAll('/', '-')}.png`), fullPage: true });
    await expectSoundLayout(page);
  }
});

test('the language switch keeps the page', async ({ page }) => {
  await page.goto('/fr/destinations/el-haouaria');
  await page.getByRole('link', { name: 'العربية' }).click();
  await expect(page).toHaveURL('/ar/destinations/el-haouaria');
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
});

test('unknown pages, destinations and languages are 404', async ({ request, page }) => {
  for (const path of ['/fr/nothing', '/fr/destinations/nothing', '/de', '/fr/activities/not-an-id']) {
    expect((await request.get(path)).status(), path).toBe(404);
  }
  await page.goto('/ar/nothing');
  await expect(page.getByRole('heading', { level: 1, name: 'هذه الصفحة غير موجودة' })).toBeVisible();
});

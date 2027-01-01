import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

/** The tests need no AI: what it may answer is fixed here. assistant-service has its own tests. */
async function answers(page: Page, body: unknown, status = 200) {
  await page.route('**/api/v1/assistant/messages', (route) => route.fulfill({ status, json: body }));
}

async function ask(page: Page, button: string, field: string, text: string) {
  await page.waitForLoadState('networkidle');
  await page.getByRole('button', { name: button, exact: true }).click();
  await page.getByLabel(field).fill(text);
  await page.getByLabel(field).press('Enter');
}

test('a message becomes a normal search that the visitor can correct', async ({ page }) => {
  await answers(page, { kind: 'SEARCH', search: { category: 'hiking', people: 7, maxPrice: 45000, date: '2099-01-02' } });
  await page.goto('/fr');
  await ask(page, 'Assistant', 'Votre message', 'une rando pour 7 personnes, 45 dinars');
  await expect(page).toHaveURL(/\/fr\/activities\?/);
  await expect(page.getByText('L’assistant a choisi ces filtres')).toBeVisible();
  await expect(page.getByText('Jusqu’à 45,000')).not.toHaveCount(0);
  await expect(page.getByRole('definition').filter({ hasText: '7' })).toBeVisible();
  await expect(page.locator('select[name=people]')).toHaveValue('7');
  await expect(page.locator('select[name=price]')).toHaveValue('45');
  await expect(page.locator('select[name=category]')).toHaveValue('hiking');
  await expect(page.locator('input[name=date]')).toHaveValue('2099-01-02');
  await page.locator('select[name=people]').selectOption('2');
  await expect(page).toHaveURL(/people=2/);
  await expect(page.getByText('L’assistant a choisi ces filtres')).toHaveCount(0);
});

for (const [language, button, field, answer] of [['fr', 'Assistant', 'Votre message', 'Vous payez en dinars'], ['ar', 'المساعد', 'رسالتك', 'تدفع بالدينار']] as const) {
  test(`a question gets the answer that we wrote, in ${language}`, async ({ page }, info) => {
    await answers(page, { kind: 'ANSWER', answer: 'EUROS' });
    await page.goto(`/${language}`);
    await ask(page, button, field, '<b>euro</b> ?');
    const window = page.getByRole('dialog');
    await expect(window.getByText(answer)).toBeVisible();
    await expect(window.getByText('<b>euro</b> ?')).toBeVisible();
    await page.screenshot({ path: info.outputPath(`assistant-${language}.png`) });
    expect(await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)).toBeLessThanOrEqual(0);
    const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa']).analyze();
    expect(violations.map((violation) => `${violation.id}: ${violation.nodes[0]?.html}`)).toEqual([]);
    await page.keyboard.press('Escape');
    await expect(window).toBeHidden();
  });
}

test('without an answer the visitor can still search and write to the team', async ({ page }) => {
  await answers(page, { code: 'ASSISTANT_BUSY' }, 503);
  await page.goto('/en');
  await ask(page, 'Assistant', 'Your message', 'kayak');
  const window = page.getByRole('dialog');
  await expect(window.getByText('Many people are writing')).toBeVisible();
  await expect(window.getByRole('link', { name: 'Contact' })).toBeVisible();
  await window.getByRole('link', { name: 'Search with these words' }).click();
  await expect(page).toHaveURL(/\/en\/activities\?q=kayak/);
});

test('the real service answers a page of this site only', async ({ page, request }) => {
  const forged = await request.post('/api/v1/assistant/messages', { data: { message: 'hello' } });
  expect(forged.status()).toBe(403);
  await page.goto('/en');
  await ask(page, 'Assistant', 'Your message', 'How do I pay?');
  // Our written answer with the model, and a way on without it.
  await expect(page.getByRole('dialog').getByText(/You pay online|The assistant is not available/)).toBeVisible({ timeout: 30_000 });
});

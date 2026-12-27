import { expect, test } from '@playwright/test';
import { expectAccessible, mailTo, newProvider, signIn, signInAsStaff } from './people';

test.use({ actionTimeout: 15_000 });

test('a new business name waits for the team, and a provider who owes nothing closes the account', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const staff = await signInAsStaff(await another(), 'MODERATOR', '/backoffice/fr/staff/names');
  const address = await newProvider(page, staff);
  const { id, businessName: old } = await (await page.request.get('/api/v1/provider/profile')).json() as { id: string; businessName: string };
  const visitor = await another();
  const wanted = `Grand Bleu ${Date.now()}`;
  const propose = async (name: string) => {
    await page.goto('/backoffice/fr/profile');
    await page.getByLabel('Nom de l’entreprise').fill(name);
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByText(/Votre nouveau nom attend l’accord/)).toContainText(old);
  };

  await propose(`${wanted} N°1`);
  await expectAccessible(page);
  const line = staff.getByRole('listitem').filter({ hasText: wanted });
  await staff.goto('/backoffice/ar/staff/names');
  await expect(line).toContainText(old);
  await expectAccessible(staff);
  await line.getByRole('button', { name: 'رفض' }).click();
  await staff.getByRole('dialog').getByRole('textbox').fill('Retirez « N°1 »');
  await staff.getByRole('dialog').getByRole('button', { name: 'رفض' }).click();
  await expect(line).toHaveCount(0);
  await mailTo(address, 'Votre nouveau nom est refusé');
  await page.goto('/backoffice/ar/profile');
  await expect(page.getByText('Retirez « N°1 »')).toBeVisible();
  await expectAccessible(page);

  await propose(wanted);
  await visitor.goto(`/fr/providers/${id}`);
  await expect(visitor.getByRole('heading', { level: 1, name: old })).toBeVisible();
  await staff.goto('/backoffice/fr/staff/names');
  await expectAccessible(staff);
  await line.getByRole('button', { name: 'Accepter' }).click();
  await expect(line).toHaveCount(0);
  await expect(async () => {
    await visitor.reload();
    await expect(visitor.getByRole('heading', { level: 1, name: wanted })).toBeVisible({ timeout: 2_000 });
  }).toPass({ timeout: 20_000 });

  await page.goto('/backoffice/fr/profile');
  await page.getByRole('link', { name: 'Voir ce qui se passe' }).click();
  await expect(page.getByText(/vos activités quittent le site/)).toBeVisible();
  if (await page.getByRole('link', { name: 'Se connecter de nouveau' }).isVisible()) {
    await page.getByRole('link', { name: 'Se connecter de nouveau' }).click();
    await page.locator('#password').fill('Dev-password-1');
    await page.locator('#kc-login, button[type=submit]').first().click();
  }
  await page.getByRole('button', { name: 'Fermer mon compte' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Fermer mon compte' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Votre compte est fermé' })).toBeVisible();
  await expect(async () => {
    expect((await visitor.request.get(`/fr/providers/${id}`)).status()).toBe(404);
  }).toPass({ timeout: 20_000 });
  await page.goto('/backoffice/fr/overview');
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, address);
  await expect(page).toHaveURL(/\/realms\//);
});

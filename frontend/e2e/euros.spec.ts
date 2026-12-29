import { expect, test } from '@playwright/test';
import { expectAccessible, newPerson, newProvider, openSession, publishActivity, signIn, signInAsStaff, tunisianDay } from './people';

test.use({ actionTimeout: 15_000 });

test('finance enters the euro rate, and travelers see about how much a price is', async ({ page, browser }) => {
  test.setTimeout(240_000);
  const title = `Euro ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const finance = await signInAsStaff(await another(), 'FINANCE', '/backoffice/fr/finance/euro');
  const price = finance.getByLabel('Prix d’un euro, en dinars');
  await price.fill('3,38');
  await expect(finance.getByText(/100,000.* seront affichés comme environ 30.€/)).toBeVisible();
  await finance.getByRole('button', { name: 'Enregistrer ce taux' }).click();
  await expect(price).toHaveValue('');
  await expect(finance.getByText(/^1 € = 3,380/).first()).toBeVisible();
  // A typing mistake is not saved at once.
  await price.fill('8,38');
  await finance.getByRole('button', { name: 'Enregistrer ce taux' }).click();
  await expect(finance.getByRole('alert')).toContainText('loin du dernier taux');
  await expectAccessible(finance);
  await finance.goto('/backoffice/ar/finance/euro');
  await expect(finance.getByText(/^1 يورو = /).first()).toBeVisible();
  await expect(finance.getByText(/8[.,]380/)).toHaveCount(0);
  await expectAccessible(finance);

  const staff = await signInAsStaff(await another(), 'MODERATOR', '/backoffice/fr/staff/activities');
  await newProvider(page, staff);
  const activity = await publishActivity(page, staff, title);
  await openSession(page, activity, tunisianDay(9), 5);

  // The pages keep a rate for a minute.
  const traveler = await another();
  await expect(async () => {
    await traveler.goto(`/fr/activities?q=${encodeURIComponent(title)}`);
    await expect(traveler.getByText(/45,500.* \(environ 13.€\)/)).toBeVisible({ timeout: 2_000 });
  }).toPass({ timeout: 90_000 });
  await expectAccessible(traveler);
  await traveler.goto(`/ar/activities/${activity}`);
  await expect(traveler.getByText(/حوالي .*13/).filter({ visible: true }).first()).toBeVisible();
  await expectAccessible(traveler);
  await traveler.goto(`/fr/activities/${activity}`);
  await expect(traveler.getByText(/environ 13.€/).filter({ visible: true }).first()).toBeVisible();
  await expectAccessible(traveler);

  await traveler.locator('#dates').getByRole('link').first().click();
  await traveler.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(traveler, await newPerson());
  await traveler.getByLabel('Nom et prénom').fill('Amel Test');
  await traveler.getByLabel('Téléphone').fill('20 000 000');
  await traveler.getByLabel('Adultes').fill('2');
  await expect(traveler.getByText(/^Environ 27.€\. Vous payez en dinars/)).toBeVisible();
  await expectAccessible(traveler);
  await traveler.getByRole('button', { name: 'Réserver ces places' }).click();
  await expect(traveler.getByText(/^Environ 27.€\. Vous payez en dinars/)).toBeVisible();
  // What is paid is in dinars only.
  await expect(traveler.getByRole('button', { name: /^Payer .*91,000/ })).toBeVisible();
  await expect(traveler.getByRole('button', { name: /€/ })).toHaveCount(0);
  await expectAccessible(traveler);
});

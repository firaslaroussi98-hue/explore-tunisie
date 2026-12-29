import { expect, test, type Page } from '@playwright/test';
import { expectAccessible, newPerson, newProvider, openSession, publishActivity, send, signIn, signInAsStaff, tunisianDay } from './people';

test.use({ actionTimeout: 15_000 });

const cookieOf = async (page: Page) => (await page.context().cookies()).find(({ name }) => name === '__Host-hotel');

async function bookAndRead(page: Page): Promise<{ partnerCode?: string }> {
  await page.getByLabel('Nom et prénom').fill('Amel Test');
  await page.getByLabel('Téléphone').fill('20 000 000');
  const request = page.waitForRequest((one) => one.method() === 'POST' && one.url().endsWith('/api/v1/bookings'));
  await page.getByRole('button', { name: 'Réserver ces places' }).click();
  const body = (await request).postDataJSON() as { partnerCode?: string };
  await expect(page).toHaveURL(/\/fr\/bookings\/[0-9a-f-]+$/);
  return body;
}

test('a visitor comes through the link of a hotel and decides whether it is remembered', async ({ page, browser }) => {
  test.setTimeout(240_000);
  const name = `Dar ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const staff = await signInAsStaff(await another(), 'MODERATOR', '/backoffice/fr/staff/activities');

  const hotel = await another();
  await hotel.goto('/login?returnTo=/fr');
  await signIn(hotel, await newPerson());
  await expect(hotel.getByRole('button', { name: 'Se déconnecter' })).toBeVisible();
  const asked = await send<{ id: string; version: number }>(hotel, 'PUT', '/me/partner-application', {
    name, contactEmail: 'dar@example.test', phone: '+216 71 000 000', address: 'Rue de la Plage', registrationNumber: 'B123',
  });
  const { code } = await send<{ code: string }>(staff, 'POST', `/admin/partners/${asked.id}/accept`, { version: asked.version });

  await newProvider(page, staff);
  const activity = await publishActivity(page, staff, `Kayak ${name}`);
  await openSession(page, activity, tunisianDay(9), 5);

  // No to the cookie: it still counts for this visit, also after the login, and nothing is stored.
  const refuses = await another();
  await refuses.goto(`/h/${code}`);
  await expect(refuses).toHaveURL(/\/(fr|ar|en)\?hotel=/);
  await refuses.goto(`/fr?hotel=${code}`);
  const question = refuses.getByRole('region', { name: 'Votre hôtel' });
  await expect(question).toContainText(name);
  await expectAccessible(refuses);
  expect(await cookieOf(refuses), 'nothing before an answer').toBeUndefined();
  await question.getByRole('button', { name: 'Non, cette visite seulement' }).click();
  await expect(question).toHaveCount(0);
  await refuses.getByRole('banner').getByRole('link', { name: 'Se connecter' }).waitFor();
  await refuses.getByRole('banner').getByRole('link', { name: 'العربية' }).click();
  await expect(refuses).toHaveURL(new RegExp(`/ar\\?via=${code}$`));
  await refuses.goto(`/fr/activities/${activity}?via=${code}`);
  await refuses.locator('#dates').getByRole('link').first().click();
  await expect(refuses).toHaveURL(/\/book\/[0-9a-f-]+$/);
  await refuses.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(refuses, await newPerson());
  await expect(refuses.getByText(`Vous êtes venu grâce à ${name}.`)).toBeVisible();
  await expectAccessible(refuses);
  expect((await bookAndRead(refuses)).partnerCode).toBe(code);
  expect(await cookieOf(refuses)).toBeUndefined();
  expect(await refuses.evaluate(() => JSON.stringify([{ ...localStorage }, { ...sessionStorage }]))).not.toContain(code);

  // Yes: the cookie holds the code for seven days, and one click takes it back.
  const agrees = await another();
  await agrees.goto(`/ar?hotel=${code}`);
  await agrees.getByRole('button', { name: 'نعم، 7 أيام' }).click();
  await expect(agrees.getByRole('region', { name: 'فندقك' })).toHaveCount(0);
  const cookie = await cookieOf(agrees);
  expect(cookie).toMatchObject({ value: code, secure: true, sameSite: 'Lax' });
  expect(Math.round((cookie!.expires - Date.now() / 1000) / 86_400)).toBe(7);
  await agrees.goto('/ar/privacy');
  await expect(agrees.getByRole('button', { name: 'عدم احتساب هذه المؤسسة' })).toBeVisible();
  await expectAccessible(agrees);
  await agrees.goto(`/fr/activities/${activity}`);
  await agrees.locator('#dates').getByRole('link').first().click();
  await agrees.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(agrees, await newPerson());
  await agrees.getByRole('button', { name: 'Ne plus compter cet établissement' }).click();
  await expect(agrees.getByText(name, { exact: false }).filter({ hasText: 'commission' })).toHaveCount(0);
  expect(await cookieOf(agrees)).toBeUndefined();
  expect((await bookAndRead(agrees)).partnerCode).toBeUndefined();

  // A link that does not work asks nothing; a suspended hotel is forgotten.
  const later = await another();
  await later.goto('/fr?hotel=zzzzzzzz');
  await expect(later.getByRole('link', { name: 'Se connecter' })).toBeVisible();
  await expect(later.getByRole('region', { name: 'Votre hôtel' })).toHaveCount(0);
  await later.goto(`/fr?hotel=${code}`);
  await later.getByRole('button', { name: 'Oui, 7 jours' }).click();
  await send(staff, 'POST', `/admin/partners/${asked.id}/suspend`, { reason: 'Test' });
  await later.goto('/fr/privacy');
  await expect.poll(() => cookieOf(later)).toBeUndefined();
  await expect(later.getByRole('button', { name: 'Ne plus compter cet établissement' })).toHaveCount(0);
});

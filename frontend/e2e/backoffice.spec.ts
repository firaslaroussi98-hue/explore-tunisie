import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';
import { newPerson, setUpSecondFactor, signIn } from './people';

const pdf = { name: 'document.pdf', mimeType: 'application/pdf', buffer: Buffer.from('%PDF-1.7 test document') };

async function expectAccessible(page: Page) {
  await expect(page.getByRole('main').getByText(/^(Chargement|Loading|جارٍ التحميل)…$/)).toHaveCount(0);
  expect((await new AxeBuilder({ page }).analyze()).violations).toEqual([]);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), 'no sideways scrolling').toBe(true);
}

test('a person applies, is approved, works as a provider and is suspended', async ({ page, browser }) => {
  test.setTimeout(150_000);
  const business = `Kayak ${Date.now()}`;

  await page.goto('/fr');
  await page.getByRole('link', { name: 'Proposer vos activités' }).click();
  await page.getByRole('link', { name: 'Se connecter' }).click();
  const applicant = await newPerson();
  await signIn(page, applicant);
  await expect(page).toHaveURL('/backoffice/fr/application');

  await page.getByLabel('Nom de l’entreprise').fill(business);
  await page.getByLabel('E-mail de contact').fill('contact@example.test');
  await page.getByLabel('Téléphone').fill('+216 00 000 000');
  await page.getByLabel('Adresse').fill('El Haouaria');
  await page.getByLabel('Numéro au registre national des entreprises').fill('0000000A');
  await page.getByLabel('Oui').check();
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Enregistrer et continuer' }).click();
  await expect(page.getByRole('heading', { name: 'Documents' })).toBeVisible();

  // A web page renamed to .pdf is refused by the service and leaves nothing behind.
  const identity = page.getByLabel('Choisir un fichier Pièce d’identité');
  await identity.setInputFiles({ ...pdf, buffer: Buffer.from('<script>alert(1)</script>') });
  await expect(page.getByRole('alert')).toContainText('Ce fichier n’est pas accepté', { timeout: 20_000 }); // first use of the storage
  await expect(page.getByText('Reçu')).toHaveCount(0);

  for (const [index, name] of ['Pièce d’identité', 'Extrait du registre des entreprises', 'Autorisation pour les activités en mer'].entries()) {
    await page.getByLabel(`Choisir un fichier ${name}`).setInputFiles(pdf);
    await expect(page.getByText('Reçu', { exact: true })).toHaveCount(index + 1);
  }
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Envoyer la demande' }).click();
  await expect(page.getByText('Votre demande est envoyée.')).toBeVisible();

  const staff = await (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  await staff.goto('/backoffice/en');
  await staff.getByRole('link', { name: 'Sign in' }).click();
  await signIn(staff, await newPerson('MODERATOR'));
  await setUpSecondFactor(staff);
  await expect(staff).toHaveURL(/\/backoffice\/en\/staff\/applications/);
  await expectAccessible(staff);
  // The oldest is first and other tests also apply, so the page is opened by its address.
  const { id } = await (await page.request.get('/api/v1/me/provider-application')).json() as { id: string };
  await staff.goto(`/backoffice/en/staff/applications/${id}`);
  await expect(staff.getByRole('heading', { level: 1, name: business })).toBeVisible();
  await expectAccessible(staff);
  const download = staff.waitForEvent('download');
  await staff.getByRole('button', { name: 'Download Identity document' }).click();
  expect((await download).suggestedFilename()).toBe('identity.pdf');

  await staff.getByRole('button', { name: 'Ask for changes' }).click();
  await expectAccessible(staff);
  await staff.getByRole('dialog').getByRole('textbox').fill('Please check the address');
  await staff.getByRole('dialog').getByRole('button', { name: 'Ask for changes' }).click();
  await expect(staff.getByText('Changes requested', { exact: true })).toBeVisible();

  await page.reload();
  await expect(page.getByText('Please check the address')).toBeVisible();
  await page.getByLabel('Adresse').fill('Port d’El Haouaria');
  await page.getByRole('button', { name: 'Envoyer la demande' }).click();
  await expect(page.getByText('Votre demande est envoyée.')).toBeVisible();

  await staff.reload();
  await expect(staff.getByText('Port d’El Haouaria')).toBeVisible();
  await staff.getByRole('button', { name: 'Approve' }).click();
  await expect(staff.getByText('Approved', { exact: true })).toBeVisible();

  // The role reaches Keycloak a few seconds later; the next login brings it.
  await page.reload();
  await expect(page.getByText('Votre demande est acceptée.')).toBeVisible();
  await expect(async () => {
    await page.goto('/backoffice/fr');
    await page.getByRole('button', { name: 'Se déconnecter' }).first().click();
    await page.waitForURL(/localhost:8080/);
    await page.goto('/backoffice/fr');
    await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
    await signIn(page, applicant);
    await expect(page.getByRole('heading', { level: 1, name: 'Mes activités' })).toBeVisible({ timeout: 5_000 });
  }).toPass({ timeout: 45_000 });
  await expect(page.getByText('Vous n’avez pas encore d’activité.')).toBeVisible();

  await page.getByRole('link', { name: 'Mon entreprise' }).click();
  await page.getByLabel('Présentation').fill('Sorties en kayak le long de la côte.');
  await page.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(page.getByText('Enregistré.')).toBeVisible();
  await expectAccessible(page);
  await page.getByRole('link', { name: 'Voir ma page publique' }).click();
  await expect(page.getByRole('heading', { level: 1, name: business })).toBeVisible();
  await expect(page.getByText('Sorties en kayak le long de la côte.')).toBeVisible();
  await expect(page.getByText('contact@example.test')).toHaveCount(0);
  await expectAccessible(page);
  const publicPage = page.url();

  await staff.getByRole('button', { name: 'Suspend the provider' }).click();
  await staff.getByRole('dialog').getByRole('textbox').fill('Test');
  await staff.getByRole('dialog').getByRole('button', { name: 'Suspend the provider' }).click();
  await expect(staff.getByText('Provider suspended', { exact: true })).toBeVisible();
  expect((await page.goto(publicPage))!.status()).toBe(404);
  // Keycloak ends the login, so the open session stops working as well.
  await expect.poll(async () => (await page.request.get('/api/v1/provider/profile')).status(), { timeout: 30_000 }).not.toBe(200);
});

test('a provider sees their own lists, and a write needs the CSRF token', async ({ page }) => {
  await page.goto('/backoffice/en/activities');
  await page.getByRole('link', { name: 'Sign in' }).click();
  await signIn(page, 'provider1', 'dev-password');
  await expect(page.getByRole('heading', { level: 1, name: 'My activities' })).toBeVisible();

  const [categories, destinations] = await Promise.all(['categories', 'destinations'].map(
    async (path) => (await page.request.get(`/api/v1/${path}`)).json() as Promise<{ id: string }[]>));
  const slug = `test-draft-${crypto.randomUUID()}`;
  const draft = { slug, categoryId: categories![0]!.id, destinationId: destinations![0]!.id };
  expect((await page.request.post('/api/v1/provider/activities', { data: draft })).status()).toBe(403);
  const csrf = (await page.context().cookies()).find((cookie) => cookie.name === 'XSRF-TOKEN')!.value;
  const created = await page.request.post('/api/v1/provider/activities', { data: draft, headers: { 'X-XSRF-TOKEN': csrf } });
  expect(created.status()).toBe(201);
  await page.reload();
  await expect(page.getByRole('main').getByRole('listitem').first()).toBeVisible();

  await page.getByRole('link', { name: 'Bookings' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Bookings' })).toBeVisible();
  await expect(page.getByRole('main').getByRole('alert')).toHaveCount(0);
  await expectAccessible(page);
});

test('a traveler is kept out of the staff and provider pages and APIs', async ({ page }) => {
  await page.goto('/backoffice/ar/staff/applications');
  await page.getByRole('link', { name: 'تسجيل الدخول' }).click();
  await signIn(page, 'traveler1', 'dev-password');
  await expect(page.getByText('لا يملك حسابك صلاحية الوصول إلى هذه الصفحة.')).toBeVisible();
  await expectAccessible(page);
  await page.goto('/backoffice/ar');
  await expect(page.getByLabel('اسم المؤسسة')).toBeVisible();
  await expectAccessible(page);
  for (const path of ['/api/v1/admin/reviews/pending', '/api/v1/admin/provider-applications', '/api/v1/provider/activities',
    '/api/v1/provider/profile', '/api/v1/admin/refunds']) {
    expect((await page.request.get(path)).status(), path).toBe(403);
  }
});

import { expect, test, type Page } from '@playwright/test';
import { expectAccessible, newPerson, setUpSecondFactor, signIn } from './people';

/** A real photo, drawn by the browser. */
async function photo(page: Page, color: string) {
  const data = await page.evaluate((fill) => {
    const canvas = document.createElement('canvas');
    canvas.width = 1200;
    canvas.height = 900;
    const context = canvas.getContext('2d')!;
    context.fillStyle = fill;
    context.fillRect(0, 0, 1200, 900);
    return canvas.toDataURL('image/jpeg').split(',')[1]!;
  }, color);
  return { name: `${color}.jpg`, mimeType: 'image/jpeg', buffer: Buffer.from(data, 'base64') };
}

test('an activity is written, approved, translated and changed without leaving the site', async ({ page, browser }) => {
  test.setTimeout(150_000);
  const title = `Kayak ${Date.now()}`;
  await page.goto('/backoffice/fr/activities');
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, 'provider1', 'dev-password');
  await page.getByRole('link', { name: 'Nouvelle activité' }).click();
  await page.getByLabel('Titre').fill(title);
  await page.getByLabel('Catégorie').selectOption({ index: 1 });
  await page.getByLabel('Destination').selectOption({ index: 1 });
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Enregistrer et continuer' }).click();
  await expect(page).toHaveURL(/\/activities\/[0-9a-f-]{36}$/);
  const id = page.url().split('/').pop()!;
  const send = page.getByRole('button', { name: 'Enregistrer et envoyer' });
  await expect(send).toBeDisabled();
  await expect(page.getByLabel('Prix par personne, en dinars')).toHaveValue('');
  await expect(page.getByLabel('Durée : heures')).toHaveValue('');

  await page.getByLabel('Résumé').fill('Deux heures le long des falaises.');
  await page.getByLabel('Description').fill('Départ du port.\nRetour avant midi.');
  await page.getByLabel('Point de rencontre').fill('Port d’El Haouaria');
  await page.getByLabel('Durée : heures').fill('2');
  await page.getByLabel('Participants, minimum').fill('1');
  await page.getByLabel('Participants, maximum').fill('8');
  await page.getByLabel('Prix par personne, en dinars').fill('45,5');
  await page.getByLabel('français').check();
  await page.getByLabel(/^Souple/).check();
  await page.getByRole('group', { name: 'Position sur la carte' }).locator('div[dir=ltr]').first().click();
  await expect(page.getByLabel('Latitude')).not.toHaveValue('');
  await page.getByLabel('Latitude').fill('37.05');
  await page.getByLabel('Longitude').fill('11.02');
  // A web page renamed to .jpg is refused by the service.
  const photos = page.getByLabel('Ajouter des photos');
  await photos.setInputFiles({ name: 'photo.jpg', mimeType: 'image/jpeg', buffer: Buffer.from('<script>alert(1)</script>') });
  await expect(page.getByRole('alert')).toContainText('Cette photo n’est pas acceptée', { timeout: 20_000 });
  await photos.setInputFiles([await photo(page, 'teal'), await photo(page, 'orange')]);
  await expect(page.getByRole('img', { name: 'Photo 2' })).toBeVisible();
  await expect.poll(() => page.getByRole('img', { name: 'Photo 2' }).evaluate((image: HTMLImageElement) => image.naturalWidth)).toBe(480);
  await expectAccessible(page);
  await send.click();
  await expect(page.getByText('Votre activité est envoyée.')).toBeVisible();
  await expectAccessible(page);
  expect((await page.request.get(`/api/v1/activities/${id}`)).status(), 'not public yet').toBe(404);

  const staff = await (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  await staff.goto('/backoffice/ar/staff/activities');
  await staff.getByRole('main').getByRole('link', { name: 'تسجيل الدخول' }).click();
  await signIn(staff, await newPerson('MODERATOR'));
  await setUpSecondFactor(staff);
  await expect(staff.getByRole('heading', { level: 1, name: 'الأنشطة للمراجعة' })).toBeVisible();
  await expectAccessible(staff);
  await staff.goto(`/backoffice/ar/staff/activities/${id}`);
  await expect(staff.getByRole('heading', { level: 1, name: title })).toBeVisible();
  await expectAccessible(staff);
  await expect(staff.getByText('null')).toHaveCount(0);
  await staff.getByRole('button', { name: 'رفض' }).click();
  await staff.getByRole('dialog').getByRole('textbox').fill('Précisez le retour');
  await staff.getByRole('dialog').getByRole('button', { name: 'رفض' }).click();
  await expect(staff.getByText('مرفوض', { exact: false }).first()).toBeVisible();

  await page.reload();
  await expect(page.getByText('Précisez le retour')).toBeVisible();
  await page.getByLabel('Description').fill('Départ du port.\nRetour à 11 h.');
  await send.click();
  await expect(page.getByText('Votre activité est envoyée.')).toBeVisible();
  await staff.reload();
  await staff.getByRole('button', { name: 'قبول' }).click();
  await expect(staff.getByRole('link', { name: 'عرض الصفحة العامة' })).toBeVisible();

  // Travelers: French as written, Arabic with the label for a text without translation.
  const visitor = await (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  await visitor.goto(`/fr/activities/${id}`);
  await expect(visitor.getByRole('heading', { level: 1, name: title })).toBeVisible();
  await expect(visitor.getByText('Retour à 11 h.')).toBeVisible();
  await expect(visitor.getByText('Texte original')).toHaveCount(0);
  await expect.poll(() => visitor.getByRole('img').first().evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0);
  await expectAccessible(visitor);
  await expect(visitor.getByRole('img', { name: title, exact: true })).toBeVisible(); // its mark on the chart

  // It can be found with a mistake in it, with filters, on the map and from its provider.
  const word = title.replace('Kayak', 'kayac');
  await visitor.goto(`/fr/activities?q=${encodeURIComponent(word)}&price=60&duration=short&people=8&language=FR`);
  await expect(visitor.getByRole('heading', { level: 2, name: title })).toBeVisible();
  await visitor.getByRole('link', { name: 'Afficher la carte' }).click();
  await expect(visitor.getByRole('link', { name: `1. ${title}` })).toBeVisible();
  await expectAccessible(visitor);
  await visitor.getByLabel('Prix par personne').selectOption('30');
  await expect(visitor).toHaveURL(/price=30/);
  await expect(visitor.getByText('Aucune activité ne correspond.')).toBeVisible();
  await visitor.getByRole('link', { name: 'Voir toutes les activités' }).click();
  await expect(visitor.getByLabel('Prix par personne')).toHaveValue('');
  await expect(visitor.getByRole('link', { name: title })).toBeVisible();
  const { providerId } = await (await visitor.request.get(`/api/v1/activities/${id}`)).json() as { providerId: string };
  await visitor.goto(`/ar/providers/${providerId}`);
  await expect(visitor.getByRole('link', { name: title })).toBeVisible();
  await expectAccessible(visitor);
  expect(await (await visitor.request.get('/sitemap.xml')).text()).toContain(`/en/activities/${id}`);

  await visitor.goto(`/ar/activities/${id}`);
  await expect(visitor.getByText('النص الأصلي')).toBeVisible();
  await expectAccessible(visitor);

  // A new price and a translation wait; the public page stays as it is until they are approved.
  await page.reload();
  await page.getByLabel('Prix par personne, en dinars').fill('60');
  await page.getByRole('button', { name: 'العربية' }).first().click();
  for (const [label, text] of [['Titre', 'جولة بالكاياك'], ['Résumé', 'ساعتان على طول الجرف'], ['Description', 'ننطلق من الميناء'], ['Point de rencontre', 'ميناء الهوارية']]) {
    await page.getByLabel(label!).fill(text!);
  }
  await send.click();
  await expect(page.getByText('Vos modifications sont envoyées.')).toBeVisible();
  await visitor.reload();
  await expect(visitor.getByText('النص الأصلي')).toBeVisible();
  await expect(visitor.getByText(/45[.,]500/).filter({ visible: true }).first()).toBeVisible();
  await staff.reload();
  await expect(staff.getByText('النسخة المقترحة').first()).toBeVisible();
  await expectAccessible(staff);
  await staff.getByRole('button', { name: 'قبول' }).click();
  await expect(staff.getByRole('button', { name: 'قبول' })).toHaveCount(0);
  await visitor.reload();
  await expect(visitor.getByRole('heading', { level: 1, name: 'جولة بالكاياك' })).toBeVisible();
  await expect(visitor.getByText(/60[.,]000/).filter({ visible: true }).first()).toBeVisible();
  await expectAccessible(visitor);

  await staff.getByRole('button', { name: 'تعليق النشاط' }).click();
  await staff.getByRole('dialog').getByRole('textbox').fill('Test');
  await staff.getByRole('dialog').getByRole('button', { name: 'تعليق النشاط' }).click();
  await expect(staff.getByRole('button', { name: 'رفع التعليق' })).toBeVisible();
  expect((await visitor.goto(`/fr/activities/${id}`))!.status()).toBe(404);
  await page.reload();
  await expect(page.getByText('Cette activité est suspendue')).toBeVisible();
  await page.getByRole('button', { name: 'Archiver l’activité' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Archiver l’activité' }).click();
  await expect(page.getByText('Cette activité est archivée.')).toBeVisible();
});

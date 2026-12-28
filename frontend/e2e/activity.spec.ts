import { expect, test } from '@playwright/test';
import { expectAccessible, expectGone, expectOnSite, newPerson, photo, setUpSecondFactor, signIn } from './people';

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
  await expect(visitor.getByRole('link', { name: /^Google Maps/ })).toHaveAttribute('href', 'https://www.google.com/maps/dir/?api=1&destination=37.05,11.02');
  await expect(visitor.getByText(/^Remboursement complet jusqu’à 24\sheures avant\. Ensuite/).filter({ visible: true }).first()).toBeVisible();

  // It can be found with a mistake in it, with filters and on the map.
  const word = title.replace('Kayak', 'kayac');
  await visitor.goto(`/fr/activities?q=${encodeURIComponent(word)}&price=60&duration=short&people=8&language=FR`);
  await expect(visitor.getByRole('heading', { level: 2, name: title })).toBeVisible();
  await visitor.getByRole('link', { name: 'Afficher la carte' }).click();
  // The only one, so it is in the middle of the map.
  const map = visitor.getByRole('region', { name: 'Carte des activités' });
  await expect(async () => {
    await map.locator('canvas').click({ timeout: 2_000 });
    await expect(map.getByRole('link', { name: title })).toBeVisible({ timeout: 2_000 });
  }).toPass({ timeout: 25_000 });
  await expectAccessible(visitor);

  // Near the visitor: 24 km away. The position is rounded, asked for by a click, and in no address.
  const sent: string[] = [];
  visitor.on('request', (request) => { if (/36\.8|11\.0/.test(request.url())) sent.push(request.url()); });
  await visitor.context().grantPermissions(['geolocation']);
  await visitor.context().setGeolocation({ latitude: 36.847512, longitude: 11.093891 });
  const asked = visitor.waitForRequest((request) => 'x-visitor-position' in request.headers());
  await visitor.getByRole('button', { name: 'Près de moi' }).click();
  expect((await asked).headers()['x-visitor-position']).toBe('36.85,11.09');
  await expect(visitor.getByRole('main').getByText('À environ 23 km de vous').first()).toBeVisible();
  await expectAccessible(visitor);
  await visitor.getByLabel('Distance').selectOption('10');
  await expect(visitor.getByText('Rien à cette distance. Essayez plus loin.')).toBeVisible();
  await visitor.getByRole('button', { name: 'Ne plus utiliser ma position' }).click();
  await expect(visitor.getByRole('heading', { level: 2, name: title })).toBeVisible();
  expect(sent).toEqual([]);

  // Its region is on the site now, in both directions of writing.
  for (const [language, name] of [['fr', 'Cap Bon'], ['ar', 'الوطن القبلي']] as const) {
    await visitor.goto(`/${language}/destinations/el-haouaria`);
    await visitor.getByRole('main').getByRole('link', { name, exact: true }).click();
    await expect(visitor.getByRole('heading', { level: 1, name })).toBeVisible();
    await expect(visitor.getByRole('heading', { level: 3, name: language === 'fr' ? 'El Haouaria' : 'الهوارية', exact: true })).toBeVisible();
    await expectAccessible(visitor);
  }
  await visitor.goto(`/fr/activities?q=${encodeURIComponent(word)}&region=cap-bon`);
  await visitor.getByLabel('Prix par personne').selectOption('30');
  await expect(visitor).toHaveURL(/price=30/);
  await expect(visitor.getByText('Aucune activité ne correspond.')).toBeVisible();
  await visitor.getByRole('link', { name: 'Voir toutes les activités' }).click();
  await expect(visitor.getByLabel('Prix par personne')).toHaveValue('');
  await expect(visitor.getByRole('link', { name: title })).toBeVisible();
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
  await expectOnSite(visitor, visitor.getByRole('heading', { level: 1, name: 'جولة بالكاياك' }));
  await expect(visitor.getByText(/60[.,]000/).filter({ visible: true }).first()).toBeVisible();
  await expectAccessible(visitor);

  await staff.getByRole('button', { name: 'تعليق النشاط' }).click();
  await staff.getByRole('dialog').getByRole('textbox').fill('Test');
  await staff.getByRole('dialog').getByRole('button', { name: 'تعليق النشاط' }).click();
  await expect(staff.getByRole('button', { name: 'رفع التعليق' })).toBeVisible();
  await expectGone(visitor, `/fr/activities/${id}`);
  await page.reload();
  await expect(page.getByText('Cette activité est suspendue')).toBeVisible();
  await page.getByRole('button', { name: 'Archiver l’activité' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Archiver l’activité' }).click();
  await expect(page.getByText('Cette activité est archivée.')).toBeVisible();
});

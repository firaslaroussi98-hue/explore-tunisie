import { execFileSync } from 'node:child_process';
import { expect, test, type Page } from '@playwright/test';
import { expectAccessible, expectGone, expectOnSite, newPerson, photo, signIn, signInAsStaff, tunisianDay } from './people';

test.use({ actionTimeout: 15_000 });

function sql(database: string, statement: string) {
  execFileSync('docker', ['exec', process.env.E2E_POSTGRES ?? 'explore-tunisia-postgres-1', 'psql', '-U', 'etx_admin', '-d', database, '-v', 'ON_ERROR_STOP=1', '-c', statement]);
}

async function signInAsAdministrator(page: Page, role = 'ADMIN') {
  await signInAsStaff(page, role, '/backoffice/fr/admin/users');
  await expect(page.getByRole('heading', { level: 1, name: 'Comptes' })).toBeVisible();
}

test('an administrator adds a category and a destination, ends them, and a super administrator restores one', async ({ page, browser }) => {
  test.setTimeout(120_000);
  const number = Date.now();
  const visitor = await (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  await signInAsAdministrator(page, 'SUPER_ADMIN');

  await page.goto('/backoffice/fr/admin/categories');
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Ajouter une catégorie' }).click();
  await page.getByLabel('Adresse de la page').fill(`test-${number}`);
  for (const [language, name] of [['Français', `Désert ${number}`], ['العربية', `صحراء ${number}`], ['English', `Desert ${number}`]] as const) {
    await page.getByRole('group', { name: language }).getByLabel('Nom').fill(name);
  }
  await page.getByLabel(/^Ordre/).fill('90000');
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(page.getByText('Enregistré.')).toBeVisible();
  await visitor.goto('/ar');
  await expectOnSite(visitor, visitor.getByRole('link', { name: `صحراء ${number}` }));

  await page.goto('/backoffice/ar/admin/categories');
  await page.getByRole('button', { name: `تعديل صحراء ${number}` }).click();
  await page.getByLabel(/^صالحة إلى/).fill(tunisianDay(3));
  await expectAccessible(page);
  await page.getByRole('button', { name: 'حفظ' }).click();
  // An end that has not come yet changes nothing on the site.
  await expect(page.getByRole('listitem').filter({ hasText: `test-${number}` }).getByText(/^تنتهي في/)).toBeVisible();
  await expectOnSite(visitor, visitor.getByRole('link', { name: `صحراء ${number}` }));
  await page.getByRole('button', { name: `تعديل صحراء ${number}` }).click();
  await page.getByLabel(/^صالحة إلى/).fill(tunisianDay());
  await page.getByRole('button', { name: 'حفظ' }).click();
  await expect(page.getByText('تم الحفظ.')).toBeVisible();
  await expect(page.getByRole('listitem').filter({ hasText: `test-${number}` })).toHaveCount(0);
  await expectOnSite(visitor, visitor.getByRole('link', { name: `صحراء ${number}` }), 0);
  await page.goto('/backoffice/ar/super/archive?kind=categories');
  const ended = page.getByRole('listitem').filter({ hasText: `test-${number}` });
  await expectAccessible(page);
  await ended.getByRole('button', { name: 'استعادة' }).click();
  await page.getByRole('dialog').getByRole('textbox').fill('ما زلنا نحتاجها');
  await expectAccessible(page);
  await page.getByRole('dialog').getByRole('button', { name: 'استعادة' }).click();
  await expect(ended).toHaveCount(0);
  await expectOnSite(visitor, visitor.getByRole('link', { name: `صحراء ${number}` }));

  // A region waits for its first activity before travelers see it.
  await page.goto('/backoffice/fr/admin/regions');
  await page.getByRole('button', { name: 'Ajouter une région' }).click();
  await page.getByLabel('Adresse de la page').fill(`region-${number}`);
  for (const [language, name] of [['Français', `Dunes ${number}`], ['العربية', `كثبان ${number}`], ['English', `Dunes ${number}`]] as const) {
    await page.getByRole('group', { name: language }).getByLabel('Nom').fill(name);
    await page.getByRole('group', { name: language }).getByLabel('Présentation').fill(`${name}.`);
  }
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(page.getByRole('listitem').filter({ hasText: `region-${number}` })).toContainText('Pas encore visible');
  await expectAccessible(page);
  await expectGone(visitor, `/fr/regions/region-${number}`);

  // A destination without photos has a plain page, also when it comes first.
  await page.goto('/backoffice/fr/admin/destinations');
  await page.getByRole('button', { name: 'Ajouter une destination' }).click();
  await page.getByLabel('Adresse de la page').fill(`test-${number}`);
  for (const [language, name] of [['Français', `Oasis ${number}`], ['العربية', `واحة ${number}`], ['English', `Oasis ${number}`]] as const) {
    await page.getByRole('group', { name: language }).getByLabel('Nom').fill(name);
    await page.getByRole('group', { name: language }).getByLabel('Présentation').fill(`${name}.`);
  }
  await page.getByLabel('Région').selectOption(`Dunes ${number}`);
  await page.getByLabel(/^Gouvernorat/).fill('Tozeur');
  await page.getByLabel('Latitude').fill('33.9');
  await page.getByLabel(/^Ordre/).fill('90000');
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(page.getByRole('alert')).toContainText('Vérifiez les champs');
  await page.getByLabel('Longitude').fill('8.1');
  await page.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(page.getByText('Enregistré.')).toBeVisible();
  for (const [language, name] of [['fr', `Oasis ${number}`], ['ar', `واحة ${number}`]] as const) {
    await visitor.goto(`/${language}/destinations/test-${number}`);
    await expect(visitor.getByRole('heading', { level: 1, name })).toBeVisible();
    await expectAccessible(visitor);
  }
  await page.getByRole('listitem').filter({ hasText: `test-${number}` }).getByRole('link', { name: /^Photos/ }).click();
  await expect(page.getByText('Aucune photo ajoutée ici.')).toBeVisible();
  await page.getByRole('button', { name: 'Ajouter une photo' }).click();
  for (const [language, words] of [['Français', `Palmiers ${number}`], ['العربية', `نخيل ${number}`], ['English', `Palm trees ${number}`]] as const) await page.getByLabel(language).fill(words);
  await page.getByLabel('Auteur').fill('Amel Test');
  await page.getByLabel(/^Licence,/).fill('CC BY-SA 4.0');
  await page.getByLabel(/^Lien vers la licence/).fill('https://creativecommons.org/licenses/by-sa/4.0/');
  await page.getByLabel(/^Fichier/).setInputFiles(await photo(page, 'green'));
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(page.getByText('En haut de la page', { exact: true })).toBeVisible({ timeout: 20_000 });
  await expectAccessible(page);
  await page.goto(page.url().replace('/fr/', '/ar/'));
  await expect(page.getByRole('img', { name: `نخيل ${number}` })).toBeVisible();
  await expectAccessible(page);
  for (const [language, words] of [['fr', `Palmiers ${number}`], ['ar', `نخيل ${number}`]] as const) {
    await expect(async () => {
      await visitor.goto(`/${language}/destinations/test-${number}`);
      await expect(visitor.getByRole('img', { name: words })).toBeVisible({ timeout: 2_000 });
    }).toPass({ timeout: 20_000 });
    await expect.poll(() => visitor.getByRole('img', { name: words }).evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0);
    await expectAccessible(visitor);
  }
  await visitor.goto('/fr/credits');
  await expectOnSite(visitor, visitor.getByRole('listitem').filter({ hasText: 'Amel Test' }).getByRole('link', { name: 'CC BY-SA 4.0' }).first());
  await page.goto('/backoffice/ar/admin/destinations');
  await page.getByRole('button', { name: `تعديل واحة ${number}` }).click();
  await page.getByLabel(/^صالحة إلى/).fill(tunisianDay());
  await expectAccessible(page);
  await page.getByRole('button', { name: 'حفظ' }).click();
  await expect(page.getByText('تم الحفظ.')).toBeVisible();
  await expect(page.getByRole('listitem').filter({ hasText: `test-${number}` })).toHaveCount(0);
  await expectGone(visitor, `/fr/destinations/test-${number}`);

  await page.goto('/backoffice/ar/admin/regions');
  await expectAccessible(page);
  await page.getByRole('button', { name: `تعديل كثبان ${number}` }).click();
  await page.getByLabel(/^صالحة إلى/).fill(tunisianDay());
  await page.getByRole('button', { name: 'حفظ' }).click();
  await page.goto('/backoffice/fr/super/archive?kind=regions');
  await expect(page.getByRole('listitem').filter({ hasText: `region-${number}` })).toBeVisible();
});

test('an administrator blocks an account, decides about a failed message and reads both in the log', async ({ page, browser }) => {
  test.setTimeout(150_000);
  const address = await newPerson('TRAVELER');
  await signInAsAdministrator(page);
  await expectAccessible(page);
  await page.getByLabel('E-mail ou numéro de compte').fill('nobody@example.test');
  await page.getByRole('button', { name: 'Chercher' }).click();
  await expect(page.getByRole('alert')).toHaveText('Aucun compte ne correspond.');
  await page.getByLabel('E-mail ou numéro de compte').fill(address);
  await page.getByRole('button', { name: 'Chercher' }).click();
  await expect(page.getByRole('heading', { name: address })).toContainText('Actif');
  expect(page.url()).not.toContain('example.test');
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Bloquer le compte' }).click();
  await page.getByRole('dialog').getByLabel(/^Raison/).fill('Insultes répétées');
  await expectAccessible(page);
  await page.getByRole('dialog').getByRole('button', { name: 'Bloquer le compte' }).click();
  await expect(page.getByRole('heading', { name: address })).toContainText('Bloqué');
  await expect(page.getByText('Le serveur de connexion applique la décision…')).toHaveCount(0, { timeout: 20_000 });

  const traveler = await (await browser.newContext()).newPage();
  await traveler.goto('/fr/bookings');
  await traveler.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(traveler, address);
  await expect(traveler.locator('#kc-login, button[type=submit]').first()).toBeVisible();
  expect(new URL(traveler.url()).pathname).toContain('/realms/');

  const id = new URL(page.url()).searchParams.get('id')!;
  await page.goto(`/backoffice/ar/admin/users?id=${id}`);
  await expect(page.getByRole('heading', { name: address })).toContainText('محظور');
  await expectAccessible(page);
  await page.getByRole('button', { name: 'رفع حظر الحساب' }).click();
  await page.getByRole('dialog').getByLabel(/^السبب/).fill('خطأ');
  await page.getByRole('dialog').getByRole('button', { name: 'رفع حظر الحساب' }).click();
  await expect(page.getByRole('heading', { name: address })).toContainText('نشط');
  await expect(page.getByText('يطبّق خادم تسجيل الدخول القرار…')).toHaveCount(0, { timeout: 20_000 });
  await traveler.goto('/fr/bookings');
  await traveler.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(traveler, address);
  await expect(traveler).toHaveURL(/\/fr\/bookings$/);

  // A message that can never be read. Trying again says so, and giving up closes it.
  const failed = crypto.randomUUID();
  sql('catalog_db', `INSERT INTO failed_event (id, topic, event_key, payload, error) VALUES ('${failed}', 'identity.provider.v1', 'x', '{"broken ${failed}', 'Unexpected end of input')`);
  await page.goto('/backoffice/fr/admin/failures?area=catalog');
  const line = page.getByRole('listitem').filter({ hasText: failed });
  await expect(line).toBeVisible();
  await line.getByText('Contenu du message').click();
  await expectAccessible(page);
  await line.getByRole('button', { name: 'Traiter à nouveau' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Traiter à nouveau' }).click();
  await expect(line.getByRole('alert')).toContainText('a échoué une fois de plus');
  await expect(line.getByText('Essais : 2')).toBeVisible();
  await page.goto('/backoffice/ar/admin/failures?area=catalog');
  await expect(line).toBeVisible();
  await expectAccessible(page);
  await line.getByRole('button', { name: 'التخلي عنها' }).click();
  await page.getByRole('dialog').getByRole('textbox').fill('رسالة تجريبية');
  await page.getByRole('dialog').getByRole('button', { name: 'التخلي عنها' }).click();
  await expect(line).toHaveCount(0);

  await page.goto(`/backoffice/fr/admin/audit?area=catalog&target=${failed}`);
  await expect(page.getByRole('main').getByRole('heading', { level: 2 })).toHaveText(['Message en échec abandonné', 'Nouvel échec d’un message']);
  await expectAccessible(page);
  // The same entries in the log of the whole site.
  await page.goto(`/backoffice/fr/admin/audit?target=${failed}`);
  await expect(page.getByRole('main').getByRole('heading', { level: 2 })).toHaveText(['Message en échec abandonné', 'Nouvel échec d’un message']);
  await expect(page.getByRole('main').getByText(/ · Activités$/)).toHaveCount(2);
  await page.goto('/backoffice/ar/admin/audit');
  await expect(page.getByRole('main').getByRole('heading', { level: 2 })).not.toHaveCount(0);
  await expectAccessible(page);
  await page.goto(`/backoffice/ar/admin/audit?area=identity&target=${id}`);
  await expect(page.getByRole('main').getByRole('heading', { level: 2 })).toHaveText(['رفع حظر حساب', 'حظر حساب']);
  await expect(page.getByText('Insultes répétées')).toBeVisible();
  await expectAccessible(page);
  await page.getByLabel('الإجراء').selectOption('USER_BLOCKED');
  await page.getByRole('button', { name: 'عرض' }).click();
  await expect(page.getByRole('main').getByRole('heading', { level: 2 })).toHaveText(['حظر حساب']);
});

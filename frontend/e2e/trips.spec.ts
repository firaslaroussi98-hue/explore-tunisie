import { expect, test } from '@playwright/test';
import { expectAccessible, expectGone, mailTo, newPerson, newProvider, openSession, photo, signIn, signInAsStaff, tunisianDay } from './people';

const pdf = { name: 'licence.pdf', mimeType: 'application/pdf', buffer: Buffer.from('%PDF-1.7 test document') };

test.use({ actionTimeout: 15_000 });

test('a licensed provider sells a trip with nights, and fetches a traveler at the hotel', async ({ page, browser }) => {
  test.setTimeout(240_000);
  const title = `Douz ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const staff = await signInAsStaff(await another(), 'MODERATOR', '/backoffice/fr/staff/activities');
  const address = await newProvider(page, staff);

  // The trip can be written before the licence is there, but not sent.
  await page.goto('/backoffice/fr/activities/new');
  await page.getByLabel('Titre').fill(title);
  await page.getByLabel('Catégorie').selectOption({ index: 1 });
  await page.getByLabel('Destination').selectOption({ index: 1 });
  await page.getByRole('button', { name: 'Enregistrer et continuer' }).click();
  await expect(page).toHaveURL(/\/activities\/[0-9a-f-]{36}$/);
  const id = page.url().split('/').pop()!;
  await page.getByLabel('Résumé').fill('Trois jours dans les dunes.');
  await page.getByLabel('Description').fill('En petit groupe.');
  await page.getByLabel('Point de rencontre').fill('Place du marché');
  await expect(page.getByLabel('Où dorment les voyageurs')).toHaveCount(0);
  await expect(page.getByRole('radio', { name: /^Voyage/ })).toHaveCount(0);
  await page.getByLabel('Nombre de nuits').fill('2');
  await expect(page.getByText(/il ne peut être envoyé qu’avec une licence acceptée/)).toBeVisible();
  await page.getByLabel('Où dorment les voyageurs').fill('Un camp de tentes, quatre personnes par tente.');
  const programme = page.getByRole('group', { name: 'Programme, jour par jour' });
  for (const [index, day] of ['Route vers le sud.', 'Marche dans les dunes.', 'Retour.'].entries()) await programme.getByLabel(`Jour ${index + 1}`).fill(day);
  await page.getByLabel('Durée : heures').fill('20');
  await expect(page.getByText('Une durée qui correspond au nombre de nuits')).toBeVisible();
  await page.getByLabel('Durée : heures').fill('56');
  await expect(page.getByText('un départ à 08:00 se termine le jour 3 à 16:00')).toBeVisible();
  await page.getByRole('group', { name: 'Jour 1' }).getByLabel('Dîner').check();
  await page.getByRole('group', { name: 'Jour 2' }).getByLabel('Petit-déjeuner').check();
  await page.getByLabel('Participants, minimum').fill('1');
  await page.getByLabel('Participants, maximum').fill('8');
  await page.getByLabel('Prix par personne, en dinars').fill('300');
  await page.getByLabel('français').check();
  await page.getByRole('radio', { name: /^Voyage .*30\sjours/ }).check();
  await page.getByLabel('Dernier moment pour réserver').selectOption('72');
  for (const [index, [place, minutes]] of [['Houmt Souk', '30'], ['Midoun', '45']].entries()) {
    await page.getByRole('button', { name: 'Ajouter un lieu' }).click();
    await page.getByLabel('Ville ou quartier').nth(index).fill(place!);
    await page.getByLabel('Minutes avant le départ').nth(index).fill(minutes!);
  }
  await page.getByLabel('Ajouter des photos').setInputFiles([await photo(page, 'orange')]);
  await expect(page.getByRole('img', { name: 'Photo 1' })).toBeVisible();
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Enregistrer et envoyer' }).click();
  await expect(page.getByRole('alert')).toContainText('demande une licence acceptée');

  await page.goto('/backoffice/ar/stays');
  await page.getByRole('button', { name: 'إرسال رخصتي' }).click();
  await expect(page.getByRole('button', { name: 'إرسال الطلب' })).toBeDisabled();
  await page.getByLabel(/رخصة الرحلات مع مبيت/).setInputFiles(pdf);
  await expect(page.getByRole('button', { name: 'إرسال الطلب' })).toBeEnabled({ timeout: 20_000 });
  await expectAccessible(page);
  await page.getByRole('button', { name: 'إرسال الطلب' }).click();
  await expect(page.getByRole('heading', { name: 'الوثائق' })).toHaveCount(0);
  await expectAccessible(page);

  const { id: licence } = await (await page.request.get('/api/v1/provider/stays-application')).json() as { id: string };
  await staff.goto(`/backoffice/ar/staff/applications/${licence}`);
  await expect(staff.getByText('الرحلات مع مبيت', { exact: true })).toBeVisible();
  await expect(staff.getByText('رخصة الرحلات مع مبيت').first()).toBeVisible();
  await expectAccessible(staff);
  await staff.getByRole('button', { name: 'قبول' }).click();
  await expect(staff.getByRole('button', { name: 'سحب الترخيص' })).toBeVisible();
  await mailTo(address, 'Vous pouvez vendre des voyages avec nuits');

  await page.goto(`/backoffice/fr/activities/${id}`);
  await expect(async () => { // catalog-service hears of the licence a moment later
    await page.getByRole('button', { name: 'Enregistrer et envoyer' }).click();
    await expect(page.getByText('Votre activité est envoyée.')).toBeVisible({ timeout: 2_000 });
  }).toPass({ timeout: 30_000 });
  await expectAccessible(page);
  await staff.goto(`/backoffice/fr/staff/activities/${id}`);
  await expect(staff.getByText('Midoun — 45 min avant le départ')).toBeVisible();
  await expect(staff.getByText('Marche dans les dunes.')).toBeVisible();
  await expectAccessible(staff);
  await staff.getByRole('button', { name: 'Accepter' }).click();
  await expect(staff.getByRole('link', { name: 'Voir la page publique' })).toBeVisible();
  const session = await openSession(page, id, tunisianDay(40), 5);

  // A traveler looks for trips with nights, in Arabic.
  const traveler = await another();
  await expect(async () => {
    await traveler.goto(`/ar/activities?q=${encodeURIComponent(title)}&nights=with`);
    await expect(traveler.getByRole('link', { name: title })).toBeVisible({ timeout: 2_000 });
  }).toPass({ timeout: 30_000 });
  await expect(traveler.getByText(/ليلتان/)).toBeVisible();
  await expectAccessible(traveler);
  await traveler.getByLabel('المبيت').selectOption({ label: 'دون مبيت' });
  await expect(traveler.getByRole('link', { name: title })).toHaveCount(0);
  await traveler.goto(`/fr/activities/${id}`);
  await expect(traveler.getByText('Compris : dîner')).toBeVisible();
  await expect(traveler.getByText(/72\sheures avant le départ/)).toBeVisible();
  await expectAccessible(traveler);
  await traveler.goto(`/ar/activities/${id}`);
  await expect(traveler.getByRole('heading', { name: 'البرنامج' })).toBeVisible();
  await expectAccessible(traveler);

  await traveler.locator('#dates').getByRole('link').first().click();
  await traveler.getByRole('main').getByRole('link', { name: 'تسجيل الدخول' }).click();
  await signIn(traveler, await newPerson());
  await traveler.getByLabel('الاسم الكامل').fill('أمل التجربة');
  await traveler.getByLabel('الهاتف').fill('20 000 000');
  await expect(traveler.getByLabel('الفندق أو العنوان')).toHaveCount(0);
  await traveler.getByLabel('من أين نأخذك؟').selectOption('Houmt Souk');
  await expect(traveler.getByRole('status').filter({ hasText: '09:00' })).toBeVisible();
  await traveler.getByLabel('الفندق أو العنوان').fill('Hotel Yasmine 12');
  await expectAccessible(traveler);
  await traveler.getByRole('button', { name: 'حجز هذه الأماكن' }).click();
  await expect(traveler.getByRole('timer')).toBeVisible();
  await expect(traveler.getByText('Hotel Yasmine 12')).toBeVisible();
  const booking = new URL(traveler.url()).pathname;

  // Nobody else reads the address before it is paid.
  await page.goto(`/backoffice/fr/sessions/${session}`);
  await expect(page.getByRole('heading', { name: 'Non payée' })).toBeVisible();
  await expect(page.getByText('Hotel Yasmine 12')).toHaveCount(0);
  await traveler.getByRole('button', { name: /^دفع / }).click();
  await traveler.getByRole('button', { name: 'Pay; the message comes twice' }).click();
  await expect(traveler.getByText('حجزك مدفوع')).toBeVisible({ timeout: 20_000 });

  await traveler.goto(booking.replace('/ar/', '/fr/'));
  await traveler.getByRole('button', { name: 'Changer le lieu ou l’adresse' }).click();
  await traveler.getByLabel('Où venir vous chercher ?').selectOption('Midoun');
  await traveler.getByLabel('Hôtel ou adresse').fill('Hotel Yasmine 14');
  await expectAccessible(traveler);
  await traveler.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(traveler.getByText('Hotel Yasmine 14')).toBeVisible();
  await expect(traveler.getByText(/08:45/)).toBeVisible();
  await page.reload();
  await expect(page.getByText('Hotel Yasmine 14')).toBeVisible();
  await expect(page.getByText(/08:45/)).toBeVisible();
  await expectAccessible(page);

  // Without the licence the trip leaves the site. What was booked stays.
  await staff.goto(`/backoffice/fr/staff/applications/${licence}`);
  await staff.getByRole('button', { name: 'Retirer l’autorisation' }).click();
  await staff.getByRole('dialog').getByRole('textbox').fill('Licence expirée');
  await expectAccessible(staff);
  await staff.getByRole('dialog').getByRole('button', { name: 'Retirer l’autorisation' }).click();
  await expect(staff.getByText('Licence expirée')).toBeVisible();
  await expectGone(traveler, `/api/v1/activities/${id}`);
  await traveler.reload();
  await expect(traveler.getByText('Hotel Yasmine 14')).toBeVisible();
  // The traveler can still choose among the places, although the page of the activity is gone.
  await traveler.getByRole('button', { name: 'Changer le lieu ou l’adresse' }).click();
  await traveler.getByLabel('Où venir vous chercher ?').selectOption('Houmt Souk');
  await traveler.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(traveler.getByText(/09:00/)).toBeVisible();
  await traveler.getByRole('button', { name: 'Venir au point de rencontre' }).click();
  await traveler.getByRole('dialog').getByRole('button', { name: 'Venir au point de rencontre' }).click();
  await expect(traveler.getByText('Hotel Yasmine 14')).toHaveCount(0);
  await page.goto('/backoffice/fr/stays');
  await expect(page.getByText('Licence expirée')).toBeVisible();
  await expectAccessible(page);

  // Support finds the paid date, and the provider sees that nobody can book it.
  const support = await signInAsStaff(await another(), 'SUPPORT', '/backoffice/fr/support/suspended');
  const line = support.getByRole('listitem').filter({ hasText: title });
  await expect(line.getByText('Sans licence pour les nuits')).toBeVisible();
  await expectAccessible(support);
  await support.goto('/backoffice/ar/support/suspended');
  await expect(line.getByText('بلا رخصة للمبيت')).toBeVisible();
  await expectAccessible(support);
  await page.goto(`/backoffice/fr/sessions/${session}`);
  await expect(page.getByText(/^Personne ne peut réserver cette date/)).toBeVisible();
});

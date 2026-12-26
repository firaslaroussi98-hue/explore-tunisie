import { expect, test } from '@playwright/test';
import { expectAccessible, newPerson, publishActivity, setUpSecondFactor, signIn } from './people';

test('a provider opens dates, and travelers find, hold and give up places', async ({ page, browser }) => {
  test.setTimeout(150_000);
  const title = `Kayak ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const day = new Date(Date.now() + 9 * 86_400_000).toISOString().slice(0, 10);

  await page.goto('/backoffice/fr/sessions');
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, 'provider1', 'dev-password');
  await expect(page.getByRole('heading', { level: 1, name: 'Calendrier' })).toBeVisible();
  const staff = await another();
  await staff.goto('/backoffice/fr/staff/activities');
  await staff.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(staff, await newPerson('MODERATOR'));
  await setUpSecondFactor(staff);
  await expect(staff.getByRole('heading', { level: 1 })).toBeVisible();
  const activity = await publishActivity(page, staff, title);

  // The provider opens the same date two weeks in a row. The copy of the activity arrives a moment later.
  await page.getByRole('link', { name: 'Ouvrir des dates' }).click();
  await page.getByRole('combobox', { name: 'Activité' }).selectOption({ label: title });
  await page.getByLabel('Jour', { exact: true }).fill(day);
  await page.getByLabel('Heure de départ, en Tunisie').fill('09:30');
  await page.getByLabel('Nombre de places').fill('3');
  await page.getByLabel(/^Prix réduit/).fill('60');
  await page.getByLabel(/^Nombre de semaines/).fill('2');
  await expectAccessible(page);
  await expect(async () => {
    await page.getByRole('button', { name: 'Ouvrir', exact: true }).click();
    await expect(page.getByRole('alert')).toContainText('Le prix ne peut pas dépasser', { timeout: 2_000 });
  }).toPass({ timeout: 30_000 });
  await page.getByLabel(/^Prix réduit/).fill('40,5');
  await page.getByRole('button', { name: 'Ouvrir', exact: true }).click();
  await expect(page).toHaveURL(new RegExp(`/sessions\\?month=${day.slice(0, 7)}$`));
  const session = page.getByRole('link', { name: `09:30 ${title}` }).first();
  await expect(session).toBeVisible();
  await expectAccessible(page);
  await session.click();
  // The calendar shows the same words for other dates, until the page of this one is there.
  await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible();
  await expect(page.getByText('0 sur 3 places prises')).toBeVisible();
  await expect(page.getByText(/40[.,]500/)).toBeVisible();
  await expectAccessible(page);

  // A traveler finds the day in Arabic and books for three.
  const traveler = await another();
  await expect(async () => {
    await traveler.goto(`/ar/activities?q=${encodeURIComponent(title)}&date=${day}&people=3`);
    await expect(traveler.getByRole('link', { name: title })).toBeVisible({ timeout: 2_000 });
  }).toPass({ timeout: 30_000 });
  await traveler.getByRole('link', { name: title }).click();
  await expect(traveler.getByRole('heading', { level: 1, name: title })).toBeVisible();
  await expectAccessible(traveler);
  await traveler.locator('#dates').getByRole('link').first().click();
  await traveler.getByRole('main').getByRole('link', { name: 'تسجيل الدخول' }).click();
  await signIn(traveler, await newPerson());
  await expect(traveler.getByRole('heading', { level: 1, name: 'الحجز' })).toBeVisible();
  await traveler.getByLabel('البالغون').fill('3');
  await traveler.getByLabel('الأطفال').fill('1');
  await expect(traveler.getByRole('button', { name: 'حجز هذه الأماكن' })).toBeDisabled();
  await traveler.getByLabel('البالغون').fill('2');
  await expect(traveler.getByText(/121[.,]500/)).toBeVisible();
  await traveler.getByLabel('الاسم الكامل').fill('أمل التجربة');
  await traveler.getByLabel('الهاتف').fill('+٢١٦ ٢٠ ٠٠٠ ٠٠٠');
  await expectAccessible(traveler);
  await traveler.getByRole('button', { name: 'حجز هذه الأماكن' }).click();
  await expect(traveler).toHaveURL(/\/ar\/bookings\/[0-9a-f-]{36}$/);
  await expect(traveler.getByRole('timer')).toHaveText(/^1[45]:\d\d$/);
  await expect(traveler.getByText('+216 20 000 000')).toBeVisible();
  await expect(traveler.getByRole('button', { name: /^دفع .*121[.,]500/ })).toBeVisible();
  await expectAccessible(traveler);
  const booking = traveler.url();

  // Everyone else: the date is full, the booking is not theirs, and the provider sees no name before payment.
  const other = await another();
  await other.goto(`/fr/activities/${activity}`);
  await expect(other.locator('#dates').getByText('Complet')).toBeVisible();
  await other.goto(booking.replace('/ar/', '/fr/'));
  await other.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(other, await newPerson());
  await expect(other.getByText('Cette réservation n’existe pas.')).toBeVisible();
  await page.reload();
  await expect(page.getByText('3 sur 3 places prises')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Non payée' })).toBeVisible();
  await expect(page.getByText('أمل التجربة')).toHaveCount(0);
  await expectAccessible(page);

  // The places are free again as soon as the traveler gives them up.
  await traveler.getByRole('button', { name: 'إلغاء الحجز' }).click();
  await traveler.getByRole('dialog').getByRole('button', { name: 'إلغاء الحجز' }).click();
  await expect(traveler.getByText('ملغى', { exact: false }).first()).toBeVisible();
  await traveler.getByRole('main').getByRole('link', { name: 'كل حجوزاتي' }).click();
  await expect(traveler.getByRole('link', { name: title })).toBeVisible();
  await expectAccessible(traveler);
  await other.goto(`/fr/activities/${activity}`);
  await other.locator('#dates').getByRole('link').first().click();
  await expect(other.getByText('Au plus 3 pour cette date.')).toBeVisible();
  await other.getByLabel('Nom et prénom').fill('Sami Test');
  await other.getByLabel('Téléphone').fill('20 000 001');
  await expectAccessible(other);
  await other.getByRole('button', { name: 'Réserver ces places' }).click();
  await expect(other.getByRole('timer')).toBeVisible();

  // The provider cancels the date; the unpaid booking ends with it.
  await page.reload();
  await page.getByRole('button', { name: 'Annuler cette date' }).click();
  await page.getByRole('dialog').getByLabel('Expliquez pourquoi').fill('Avis de tempête');
  await page.getByRole('dialog').getByRole('button', { name: 'Annuler cette date' }).click();
  await expect(page.getByText('0 sur 3 places prises')).toBeVisible();
  await other.reload();
  await expect(other.getByRole('status').filter({ hasText: 'Annulée' })).toBeVisible();
  await expect(other.getByText('Avis de tempête')).toBeVisible();
  await expect(other.getByRole('timer')).toHaveCount(0);
});

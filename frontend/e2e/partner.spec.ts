import { expect, test, type Page } from '@playwright/test';
import { expectAccessible, letTimePass, mailTo, newPerson, newProvider, openSession, publishActivity, send, signIn, signInAsStaff, tunisianDay } from './people';

test.use({ actionTimeout: 15_000 });

/** The role reaches the login server a few seconds after the decision; the next login brings it. */
async function signInAgain(page: Page, address: string) {
  await expect(async () => {
    await page.goto('/backoffice/fr/partner');
    await page.getByRole('button', { name: 'Se déconnecter' }).first().click();
    await page.waitForURL(/^https?:\/\/[^/]+\/(fr|ar|en)/);
    await page.goto('/backoffice/fr/partner');
    await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
    await signIn(page, address);
    await expect(page.getByLabel('Votre lien')).toBeVisible({ timeout: 5_000 });
  }).toPass({ timeout: 45_000 });
}

test('a hotel becomes a partner, earns its share and is paid', async ({ page, browser }) => {
  test.setTimeout(300_000);
  const name = `Dar ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const staff = await signInAsStaff(await another(), 'MODERATOR', '/backoffice/fr/staff/partners');

  // A newcomer finds the page, asks, and corrects the request while it waits.
  const hotel = await another();
  const address = await newPerson();
  await hotel.goto('/backoffice/fr/application');
  await hotel.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(hotel, address);
  await hotel.getByRole('link', { name: 'Vous avez un hôtel ? Devenez partenaire' }).click();
  await expect(hotel.getByRole('button', { name: 'Envoyer la demande' })).toBeVisible();
  await expectAccessible(hotel);
  await hotel.getByLabel('Nom de l’hôtel').fill(name);
  await hotel.getByLabel('Numéro au registre national des entreprises').fill('B123');
  await hotel.getByLabel('E-mail de contact').fill('dar@example.test');
  await hotel.getByLabel('Téléphone').fill('+216 71 000 000');
  await hotel.getByLabel('Adresse').fill('Rue de la Plage');
  await hotel.getByRole('button', { name: 'Envoyer la demande' }).click();
  await expect(hotel.getByText(/^Votre demande est envoyée/)).toBeVisible();
  await expectAccessible(hotel);

  // The team refuses it with a reason; the hotel corrects it, and the team accepts.
  const open = async () => {
    await staff.goto('/backoffice/fr/staff/partners');
    await expect(staff.getByRole('heading', { level: 2 }).first()).toBeVisible();
    await expectAccessible(staff);
    await staff.getByRole('link', { name }).click();
    await expect(staff.getByRole('heading', { level: 1, name })).toBeVisible();
  };
  await open();
  await expectAccessible(staff);
  await staff.getByRole('button', { name: 'Refuser' }).click();
  await staff.getByRole('dialog').getByRole('textbox').fill('Le numéro est faux');
  await staff.getByRole('dialog').getByRole('button', { name: 'Refuser' }).click();
  await expect(staff.getByText('Refusé', { exact: true })).toBeVisible();
  await hotel.reload();
  await expect(hotel.getByText('Le numéro est faux')).toBeVisible();
  await hotel.getByLabel('Numéro au registre national des entreprises').fill('B124');
  await hotel.getByRole('button', { name: 'Envoyer la demande' }).click();
  await expect(hotel.getByText(/^Votre demande est envoyée/)).toBeVisible();
  await open();
  await expect(staff.getByText('B124')).toBeVisible();
  await staff.getByRole('button', { name: 'Accepter' }).click();
  await expect(staff.getByText('Partenaire', { exact: true })).toBeVisible();
  await expectAccessible(staff);
  expect(await mailTo(address, 'Votre hôtel est maintenant partenaire')).toContain('/backoffice/fr/partner');

  // The link and the picture to print.
  await signInAgain(hotel, address);
  await expectAccessible(hotel);
  const link = await hotel.getByLabel('Votre lien').inputValue();
  expect(link).toMatch(/\/h\/[a-z2-9]{8}$/);
  const download = hotel.waitForEvent('download');
  await hotel.getByRole('button', { name: 'Télécharger l’image' }).click();
  expect((await download).suggestedFilename()).toBe(`explore-tunisia-${link.slice(-8)}.png`);
  await hotel.goto('/backoffice/ar/partner');
  await expect(hotel.getByRole('textbox').first()).toHaveValue(link);
  await expectAccessible(hotel);
  await hotel.goto('/backoffice/ar/partner/earnings');
  await expect(hotel.getByText('لا توجد حركات حتى الآن.')).toBeVisible();
  await expectAccessible(hotel);

  // A guest books with the link and pays; the outing takes place.
  await newProvider(page, staff);
  const activity = await publishActivity(page, staff, `Kayak ${name}`);
  const session = await openSession(page, activity, tunisianDay(9), 5);
  const guest = await another();
  await guest.goto('/fr/bookings');
  await guest.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(guest, await newPerson());
  await expect(guest).toHaveURL(/\/fr\/bookings$/);
  const { id: booking } = await send<{ id: string }>(guest, 'POST', '/bookings', {
    scheduleId: session, adults: 1, children: 0, contactName: 'Amel Test', contactPhone: '20000000', totalAmount: 45_500, cancellationPolicy: 'FLEXIBLE',
    language: 'fr', partnerCode: link.slice(-8),
  }, { 'Idempotency-Key': crypto.randomUUID() });
  await guest.goto(`/fr/bookings/${booking}`);
  await guest.getByRole('button', { name: /^Payer/ }).click();
  await guest.getByRole('button', { name: 'Pay', exact: true }).click();
  await expect(guest.getByText('Votre réservation est payée')).toBeVisible({ timeout: 20_000 });
  letTimePass(session);
  await send(page, 'POST', `/provider/bookings/${booking}/completion`);

  // 5% of 45.500 dinars, without a date or the booking.
  await hotel.goto('/backoffice/fr/partner/earnings');
  await expect(async () => {
    await hotel.reload();
    await expect(hotel.getByText('Part de l’hôtel : 5 % du prix')).toBeVisible({ timeout: 2_000 });
  }).toPass({ timeout: 20_000 });
  await expect(hotel.getByText(/2[.,]275/).first()).toBeVisible();
  await expect(hotel.getByRole('main')).not.toContainText(booking);
  await hotel.getByLabel('Titulaire du compte').fill('Dar Jasmin');
  await hotel.getByLabel('RIB ou IBAN').fill('10006035183598478831');
  await hotel.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(hotel.getByText('•••• 8831')).toBeVisible();
  await expectAccessible(hotel);
  await hotel.goto('/backoffice/ar/partner/earnings');
  await expect(hotel.getByText('•••• 8831')).toBeVisible();
  await expectAccessible(hotel);
  await mailTo(address, 'Vos coordonnées bancaires ont changé');

  const finance = await signInAsStaff(await another(), 'FINANCE', '/backoffice/fr/finance/partners');
  await expect(finance.getByRole('link', { name })).toBeVisible();
  await expectAccessible(finance);
  await finance.getByRole('link', { name }).click();
  await finance.getByRole('button', { name: 'Ouvrir les coordonnées bancaires' }).click();
  await expect(finance.getByText('TN59 1000 6035 1835 9847 8831')).toBeVisible();
  await finance.getByLabel('Montant envoyé, en dinars').fill('2,275');
  await finance.getByLabel(/^Référence du virement/).fill('Virement 7');
  await finance.getByRole('button', { name: 'Noter un virement' }).click();
  await expect(finance.getByText('Virement 7')).toBeVisible();
  await expect(finance.getByText(/^À payer : 0[.,]000/)).toBeVisible();
  await expectAccessible(finance);
  await hotel.goto('/backoffice/fr/partner/earnings');
  await expect(hotel.getByText('Virement 7')).toBeVisible();
});

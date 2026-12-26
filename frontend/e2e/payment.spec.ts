import { expect, test, type Page } from '@playwright/test';
import { expectAccessible, newPerson, openSession, publishActivity, send, setUpSecondFactor, signIn } from './people';

const day = new Date(Date.now() + 9 * 86_400_000).toISOString().slice(0, 10);

/** A provider and a staff member of the given role, both signed in, and a published activity with one date. */
async function prepare(page: Page, another: () => Promise<Page>, title: string, places: number) {
  await page.goto('/backoffice/fr/sessions');
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, 'provider1', 'dev-password');
  await expect(page.getByRole('heading', { level: 1, name: 'Calendrier' })).toBeVisible();
  const moderator = await staff(await another(), 'MODERATOR', '/backoffice/fr/staff/activities');
  const activity = await publishActivity(page, moderator, title);
  const session = await openSession(page, activity, day, places);
  return { activity, session };
}

async function staff(page: Page, role: string, path: string): Promise<Page> {
  await page.goto(path);
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, await newPerson(role));
  await setUpSecondFactor(page);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  return page;
}

const words = {
  fr: { signIn: 'Se connecter', name: 'Nom et prénom', phone: 'Téléphone', book: 'Réserver ces places', pay: /^Payer .*45[.,]500/, failed: 'Le paiement n’a pas abouti', confirmed: 'Confirmée', paid: 'Votre réservation est payée' },
  ar: { signIn: 'تسجيل الدخول', name: 'الاسم الكامل', phone: 'الهاتف', book: 'حجز هذه الأماكن', pay: /^دفع .*45[.,]500/, failed: 'لم ينجح الدفع', confirmed: 'مؤكد', paid: 'حجزك مدفوع' },
};

test('travelers search, book and pay in French and in Arabic', async ({ page, browser }) => {
  test.setTimeout(150_000);
  const title = `Voile ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const { session } = await prepare(page, another, title, 5);

  for (const language of ['fr', 'ar'] as const) {
    const text = words[language];
    const traveler = await another();
    await expect(async () => {
      await traveler.goto(`/${language}/activities?q=${encodeURIComponent(title)}&date=${day}`);
      await expect(traveler.getByRole('link', { name: title })).toBeVisible({ timeout: 2_000 });
    }).toPass({ timeout: 30_000 });
    await traveler.getByRole('link', { name: title }).click();
    await traveler.locator('#dates').getByRole('link').first().click();
    await traveler.getByRole('main').getByRole('link', { name: text.signIn }).click();
    await signIn(traveler, await newPerson());
    await traveler.getByLabel(text.name).fill('Amel Test');
    await traveler.getByLabel(text.phone).fill('20 000 000');
    await traveler.getByRole('button', { name: text.book }).click();
    await expect(traveler.getByRole('timer')).toBeVisible();

    // The card is refused: the places stay, and the traveler tries again.
    await traveler.getByRole('button', { name: text.pay }).click();
    await expect(traveler.getByRole('heading', { name: 'Payment simulator' })).toBeVisible();
    await expectAccessible(traveler);
    await traveler.getByRole('button', { name: 'Card refused' }).click();
    await expect(traveler.getByRole('alert').filter({ hasText: text.failed })).toBeVisible();
    await expect(traveler.getByRole('timer')).toBeVisible();
    await expectAccessible(traveler);

    // In French the message arrives twice, in Arabic never: the result is the same.
    await traveler.getByRole('button', { name: text.pay }).click();
    await traveler.getByRole('button', { name: language === 'fr' ? 'Pay; the message comes twice' : 'Pay; the message never comes' }).click();
    await expect(traveler).toHaveURL(new RegExp(`/${language}/bookings/[0-9a-f-]{36}\\?payment=return$`));
    await expect(traveler.getByRole('status').filter({ hasText: text.confirmed })).toBeVisible({ timeout: 20_000 });
    await expect(traveler.getByText(text.paid)).toBeVisible();
    await expect(traveler.getByRole('timer')).toHaveCount(0);
    await expectAccessible(traveler);
  }

  // Only now does the provider see who comes.
  await page.goto(`/backoffice/fr/sessions/${session}`);
  await expect(page.getByText('2 sur 5 places prises')).toBeVisible();
  await expect(page.getByText('Amel Test')).toHaveCount(2);
});

test('money that comes too late goes back, and finance handles a refund that is refused', async ({ page, browser }) => {
  test.setTimeout(150_000);
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const { session } = await prepare(page, another, `Plongée ${Date.now()}`, 5);
  const traveler = await another();
  await traveler.goto('/fr/bookings');
  await traveler.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(traveler, await newPerson());
  await expect(traveler.getByText('Vous n’avez pas encore de réservation.')).toBeVisible();
  const book = () => send<{ id: string }>(traveler, 'POST', '/bookings', {
    scheduleId: session, adults: 1, children: 0, contactName: 'Amel Test', contactPhone: '20000000', totalAmount: 45_500, cancellationPolicy: 'FLEXIBLE',
  }, { 'Idempotency-Key': crypto.randomUUID() });

  /** Leaves the payment page open, gives up the booking, then pays all the same. */
  const payTooLate = async (refund: string) => {
    const booking = await book();
    await traveler.goto(`/fr/bookings/${booking.id}`);
    await traveler.getByRole('button', { name: /^Payer/ }).click();
    await expect(traveler.getByRole('heading', { name: 'Payment simulator' })).toBeVisible();
    await send(traveler, 'POST', `/bookings/${booking.id}/cancellation-requests`);
    await traveler.getByLabel('If the money must go back').selectOption(refund);
    await traveler.getByRole('button', { name: 'Pay', exact: true }).click();
    await expect(traveler.getByRole('heading', { name: 'Remboursement' })).toBeVisible({ timeout: 20_000 });
    return booking.id;
  };
  await payTooLate('WORKS');
  await expect(traveler.getByText(/45[.,]500.* ont été remboursés le/)).toBeVisible({ timeout: 45_000 });
  await expectAccessible(traveler);
  const booking = await payTooLate('REFUSED');
  await expect(traveler.getByText(/45[.,]500.* vous sont remboursés en totalité/)).toBeVisible();

  const finance = await staff(await another(), 'FINANCE', '/backoffice/fr/finance/refunds');
  const line = finance.getByRole('listitem').filter({ hasText: booking });
  await expect(async () => {
    await finance.reload();
    await expect(line).toBeVisible({ timeout: 2_000 });
  }).toPass({ timeout: 30_000 });
  await expect(line.getByText('Refusé')).toBeVisible();
  await expect(finance.getByText('Amel Test').and(finance.getByRole('listitem'))).toHaveCount(0);
  await expectAccessible(finance);
  await line.getByRole('button', { name: 'Marquer comme remboursé' }).click();
  await finance.getByLabel(/^Ce que vous avez vérifié/).and(finance.locator(':visible')).fill('Virement fait à la main');
  await finance.getByRole('dialog').getByRole('button', { name: 'Marquer comme remboursé' }).click();
  await expect(line).toHaveCount(0);
  await finance.goto('/backoffice/ar/finance/payments');
  await expect(finance.getByRole('heading', { level: 1, name: 'مدفوعات للتحقق' })).toBeVisible();
  await expectAccessible(finance);
  await traveler.reload();
  await expect(traveler.getByText(/45[.,]500.* ont été remboursés le/)).toBeVisible();
});

import { readFile } from 'node:fs/promises';
import { expect, test, type Page } from '@playwright/test';
import { expectAccessible, mailTo, newPerson, newProvider, openSession, publishActivity, send, setUpSecondFactor, signIn } from './people';

const day = new Date(Date.now() + 9 * 86_400_000).toISOString().slice(0, 10);

/** provider1 signed in, with a published activity that has one date. */
async function prepare(page: Page, another: () => Promise<Page>, title: string, places: number, policy = 'FLEXIBLE') {
  await page.goto('/backoffice/fr/sessions');
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(page, 'provider1', 'dev-password');
  await expect(page.getByRole('heading', { level: 1, name: 'Calendrier' })).toBeVisible();
  return publish(page, await staff(await another(), 'MODERATOR', '/backoffice/fr/staff/activities'), title, places, policy);
}

async function publish(page: Page, moderator: Page, title: string, places: number, policy = 'FLEXIBLE') {
  const activity = await publishActivity(page, moderator, title, policy);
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
  fr: { signIn: 'Se connecter', name: 'Nom et prénom', phone: 'Téléphone', book: 'Réserver ces places', pay: /^Payer .*45[.,]500/, failed: 'Le paiement n’a pas abouti', confirmed: 'Confirmée', paid: 'Votre réservation est payée', cancel: 'Annuler la réservation', all: /tout vous est remboursé : .*45[.,]500/, cancelled: 'Vous avez annulé cette réservation.', mail: 'Votre réservation est confirmée', mailRefunded: 'Votre remboursement est fait', cancelledMessage: 'Vous avez annulé votre réservation', unread: /^Notifications \(\d+\)$/, newBooking: 'Nouvelle réservation', back: /45[.,]500.* (vous sont remboursés en totalité|ont été remboursés le)/ },
  ar: { signIn: 'تسجيل الدخول', name: 'الاسم الكامل', phone: 'الهاتف', book: 'حجز هذه الأماكن', pay: /^دفع .*45[.,]500/, failed: 'لم ينجح الدفع', confirmed: 'مؤكد', paid: 'حجزك مدفوع', cancel: 'إلغاء الحجز', all: /نعيد إليك المبلغ كاملا: .*45[.,]500/, cancelled: 'لقد ألغيت هذا الحجز.', mail: 'حجزك مؤكد', mailRefunded: 'تم إرجاع المبلغ', cancelledMessage: 'لقد ألغيت حجزك', unread: /^الإشعارات \(\d+\)$/, newBooking: 'حجز جديد', back: /(نعيد إليك .*45[.,]500.* كاملة|تمت إعادة .*45[.,]500)/ },
};

test('travelers search, book, pay and cancel in French and in Arabic', async ({ page, browser }) => {
  test.setTimeout(200_000);
  const title = `Voile ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const moderator = await staff(await another(), 'MODERATOR', '/backoffice/fr/staff/activities');
  const provider = await newProvider(page, moderator);
  await mailTo(provider, 'Votre demande est acceptée');
  const { session } = await publish(page, moderator, title, 5);

  const travelers: [Page, 'fr' | 'ar', string][] = [];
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
    const address = await newPerson();
    await signIn(traveler, address);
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
    travelers.push([traveler, language, address]);
    const confirmation = await mailTo(address, text.mail);
    expect(confirmation).toContain(title);
    expect(confirmation).toContain(new URL(traveler.url()).pathname);
  }

  // Only now does the provider see who comes.
  await page.goto(`/backoffice/fr/sessions/${session}`);
  await expect(page.getByText('2 sur 5 places prises')).toBeVisible();
  await expect(page.getByRole('main').getByText('Amel Test')).toHaveCount(2); // the header names the provider

  // The exact refund is shown before anything is cancelled.
  for (const [traveler, language, address] of travelers) {
    const text = words[language];
    await expect(traveler.getByText(text.all).first()).toBeVisible();
    await traveler.getByRole('button', { name: text.cancel }).click();
    await expect(traveler.getByRole('dialog').getByText(text.all)).toBeVisible();
    await traveler.getByRole('dialog').getByRole('button', { name: text.cancel }).click();
    await expect(traveler.getByText(text.cancelled)).toBeVisible();
    await expect(traveler.getByText(text.back)).toBeVisible({ timeout: 20_000 });
    await expect(traveler.getByRole('button', { name: text.cancel })).toHaveCount(0);
    await expectAccessible(traveler);
    await mailTo(address, text.mailRefunded);

    // The same on the site, in the language of the page. Opening a message marks it as read.
    await traveler.goto(`/${language}/notifications`);
    await expect(traveler.getByRole('link', { name: text.cancelledMessage })).toBeVisible();
    await expect(traveler.getByRole('navigation').getByRole('link', { name: text.unread })).toBeVisible();
    await expectAccessible(traveler);
    await traveler.getByRole('link', { name: text.cancelledMessage }).click();
    await expect(traveler).toHaveURL(new RegExp(`/${language}/bookings/[0-9a-f-]{36}$`));
  }
  await page.reload();
  await expect(page.getByText('0 sur 5 places prises')).toBeVisible();

  // The provider was told as well, without a name.
  const booked = await mailTo(provider, words.fr.newBooking, 2);
  expect(booked).toContain(title);
  expect(booked).not.toContain('Amel');
  for (const language of ['fr', 'ar'] as const) {
    await page.goto(`/backoffice/${language}/notifications`);
    const told = page.getByRole('listitem').filter({ hasText: title });
    await expect(told.filter({ hasText: words[language].newBooking }).first()).toBeVisible();
    await expect(page.getByRole('main').getByText('Amel Test')).toHaveCount(0);
    await expectAccessible(page);
  }
});

test('a part comes back, support and the provider give everything back, and finance pays the provider', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const { session } = await prepare(page, another, `Pêche ${Date.now()}`, 5, 'STRICT');
  const traveler = await another();
  await traveler.goto('/fr/bookings');
  await traveler.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(traveler, await newPerson());
  await expect(traveler.getByText('Vous n’avez pas encore de réservation.')).toBeVisible();
  const paid = async () => {
    const { id } = await send<{ id: string }>(traveler, 'POST', '/bookings', {
      scheduleId: session, adults: 1, children: 0, contactName: 'Amel Test', contactPhone: '20000000', totalAmount: 45_500, cancellationPolicy: 'STRICT',
    }, { 'Idempotency-Key': crypto.randomUUID() });
    await traveler.goto(`/fr/bookings/${id}`);
    await traveler.getByRole('button', { name: /^Payer/ }).click();
    await traveler.getByRole('button', { name: 'Pay', exact: true }).click();
    await expect(traveler.getByText('Votre réservation est payée')).toBeVisible({ timeout: 20_000 });
    return id;
  };

  // The rule gives half back, more than a week before.
  const half = await paid();
  await expect(traveler.getByText(/22[.,]750.* vous sont remboursés sur les .*45[.,]500.* payés\. Ce montant est valable jusqu’à/)).toBeVisible();
  await expectAccessible(traveler);
  await traveler.getByRole('button', { name: 'Annuler la réservation' }).click();
  await traveler.getByRole('dialog').getByRole('button', { name: 'Annuler la réservation' }).click();
  await expect(traveler.getByText('Vous avez annulé cette réservation.')).toBeVisible();
  await expect(traveler.getByText(/22[.,]750.* ont été remboursés le/)).toBeVisible({ timeout: 60_000 });

  // Support finds the booking by its number and gives everything back.
  const helped = await paid();
  const support = await staff(await another(), 'SUPPORT', '/backoffice/fr/support/bookings');
  await support.getByLabel(/^Numéro de réservation/).fill(helped);
  await support.getByRole('button', { name: 'Chercher' }).click();
  await expect(support.getByText('Confirmée')).toBeVisible();
  await expect(support.getByRole('main').getByText('Amel Test')).toHaveCount(0);
  await expectAccessible(support);
  await support.goto(`/backoffice/ar/support/bookings?number=${helped}`);
  await expect(support.getByText('مؤكد')).toBeVisible();
  await expectAccessible(support);
  await support.goto(`/backoffice/fr/support/bookings?number=${helped}`);
  await support.getByRole('button', { name: /^Annuler et tout rembourser/ }).click();
  await support.getByRole('dialog').getByLabel(/^Motif/).fill('Le voyageur est malade');
  await expectAccessible(support);
  await support.getByRole('dialog').getByRole('button', { name: /^Annuler et tout rembourser/ }).click();
  await expect(support.getByText(/^Annulée par l’équipe le/)).toBeVisible();
  await traveler.reload();
  await expect(traveler.getByText(/L’équipe d’Explore Tunisia a annulé/)).toBeVisible();
  await expect(traveler.getByText('Le voyageur est malade')).toHaveCount(0);
  await expect(traveler.getByText(/45[.,]500.* (vous sont remboursés en totalité|ont été remboursés le)/)).toBeVisible({ timeout: 20_000 });

  // The provider cancels the date, and says why.
  await paid();
  await page.goto(`/backoffice/fr/sessions/${session}`);
  await page.getByRole('button', { name: 'Annuler cette date' }).click();
  await page.getByRole('dialog').getByLabel('Expliquez pourquoi').fill('Le bateau est en panne');
  await expectAccessible(page);
  await page.getByRole('dialog').getByRole('button', { name: 'Annuler cette date' }).click();
  await expect(page.getByText('0 sur 5 places prises')).toBeVisible();
  await traveler.reload();
  await expect(traveler.getByText('Le bateau est en panne')).toBeVisible();
  await expect(traveler.getByText(/45[.,]500.* (vous sont remboursés en totalité|ont été remboursés le)/)).toBeVisible({ timeout: 20_000 });

  // Only the half that was kept is shared: 22.750, of which 15 % stay with the site.
  await page.goto('/backoffice/fr/earnings');
  const lines = page.getByRole('listitem').filter({ hasText: half });
  await expect(lines).toHaveCount(3);
  await expect(lines.filter({ hasText: 'Commission du site : 15 %' })).toContainText(/3[.,]412/);
  await expect(page.getByRole('listitem').filter({ hasText: helped })).toHaveCount(0);
  await expectAccessible(page);
  await page.goto('/backoffice/ar/earnings');
  await expect(page.getByText('يدين لك الموقع بمبلغ')).toBeVisible();
  await expectAccessible(page);
  await page.goto('/backoffice/fr/earnings');

  // The money goes to a checked account number, of which the page only shows the end.
  await page.getByLabel('Titulaire du compte').fill('Kayak El Haouaria');
  await page.getByLabel(/^RIB ou IBAN/).fill('10006035183598478832');
  const saveAccount = page.getByRole('button', { name: /^(Changer le compte|Enregistrer)$/ });
  await saveAccount.click();
  await expect(page.getByRole('alert')).toContainText('Ce n’est pas un numéro de compte tunisien');
  await page.getByLabel(/^RIB ou IBAN/).fill('10 006 0351835984788 31');
  await saveAccount.click();
  await expect(page.getByText('Enregistré.')).toBeVisible();
  await expect(page.getByText(/^•••• \d+$/).first()).toBeVisible();
  await expect(page.getByRole('main')).not.toContainText('3518359847');
  const downloading = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Télécharger' }).click();
  const statement = await downloading;
  expect(statement.suggestedFilename()).toMatch(/^statement-20\d\d-\d\d-20\d\d-\d\d\.csv$/);
  expect(await readFile(await statement.path(), 'utf8')).toContain(half);

  const { id: provider } = await (await page.request.get('/api/v1/provider/earnings')).json() as { id: string };
  const finance = await staff(await another(), 'FINANCE', '/backoffice/fr/finance/earnings');
  await expectAccessible(finance);
  await finance.locator(`a[href$="${provider}"]`).click();
  await finance.getByRole('button', { name: 'Ouvrir les coordonnées bancaires' }).click();
  await expect(finance.getByText('TN59 1000 6035 1835 9847 8831')).toBeVisible();
  await expectAccessible(finance);
  const note = `Virement ${crypto.randomUUID()}`;
  await finance.getByLabel(/^Montant envoyé/).fill('1,5');
  await finance.getByLabel(/^Référence du virement/).fill(note);
  await finance.getByRole('button', { name: 'Noter un virement' }).click();
  const transfer = finance.getByRole('listitem').filter({ hasText: note });
  await expect(transfer).toContainText(/1[.,]500/);
  await expect(transfer).toContainText('Vers le compte');
  await expectAccessible(finance);
  await page.reload();
  await expect(page.getByRole('listitem').filter({ hasText: note })).toContainText('Virement envoyé');
  await transfer.getByRole('button', { name: 'Annuler ce virement' }).click();
  await finance.getByRole('dialog').getByLabel(/^Motif/).fill('Mauvais compte');
  await finance.getByRole('dialog').getByRole('button', { name: 'Annuler ce virement' }).click();
  await expect(transfer.getByRole('button')).toHaveCount(0);
  await finance.goto(`/backoffice/ar/finance/earnings/${provider}`);
  await expect(finance.getByText('تحويل ملغى').first()).toBeVisible();
  await expectAccessible(finance);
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

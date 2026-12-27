import { execFileSync } from 'node:child_process';
import { expect, test, type Page } from '@playwright/test';
import { expectAccessible, mailTo, newPerson, newProvider, openSession, publishActivity, send, setUpSecondFactor, signIn } from './people';

test.use({ actionTimeout: 15_000 });
const day = new Date(Date.now() + 9 * 86_400_000).toISOString().slice(0, 10);

/** Nobody can book an outing that is over, so this one is moved two days back once it is paid. */
function letTimePass(session: string) {
  expect(session).toMatch(/^[0-9a-f-]{36}$/);
  execFileSync('docker', ['exec', process.env.E2E_POSTGRES ?? 'explore-tunisia-postgres-1', 'psql', '-U', 'etx_admin', '-d', 'booking_db', '-v', 'ON_ERROR_STOP=1', '-c', `
    UPDATE activity_schedule SET start_at = now() - interval '50 hours', end_at = now() - interval '48 hours', booking_closes_at = now() - interval '62 hours' WHERE id = '${session}';
    UPDATE booking SET session_start_at = now() - interval '50 hours', session_end_at = now() - interval '48 hours' WHERE schedule_id = '${session}'`]);
}

const words = {
  fr: { early: /ne peut pas recevoir d’avis pour le moment/, signIn: 'Se connecter', pay: /^Payer/, paid: 'Votre réservation est payée', mail: 'Comment était votre sortie ?', told: 'Donnez votre avis', write: 'Mon avis', best: 'Très bien', comment: /^Votre commentaire/, send: 'Envoyer mon avis', waiting: /Notre équipe vérifie votre avis/, online: 'Votre avis est publié.', text: 'Une matinée magnifique, le guide connaît chaque grotte.' },
  ar: { early: /لا يمكن تقييم هذا الحجز حاليا/, signIn: 'تسجيل الدخول', pay: /^دفع/, paid: 'حجزك مدفوع', mail: 'كيف كانت رحلتك؟', told: 'شاركنا رأيك', write: 'تقييمي', best: 'ممتاز', comment: /^تعليقك/, send: 'إرسال تقييمي', waiting: /يتحقق فريقنا من تقييمك/, online: 'تقييمك منشور.', text: 'رحلة جميلة جدا والبحر كان هادئا.' },
};

test('travelers review an outing in French and in Arabic, the provider answers, and staff remove what is reported', async ({ page, browser }) => {
  test.setTimeout(240_000);
  const title = `Grottes ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const staff = await another();
  await staff.goto('/backoffice/fr/staff/reviews');
  await staff.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await signIn(staff, await newPerson('MODERATOR'));
  await setUpSecondFactor(staff);
  await expect(staff.getByRole('heading', { level: 1, name: 'Avis à vérifier' })).toBeVisible();
  await newProvider(page, staff);
  const activity = await publishActivity(page, staff, title);
  const session = await openSession(page, activity, day, 5);

  const travelers: { traveler: Page; language: 'fr' | 'ar'; booking: string; address: string }[] = [];
  for (const language of ['fr', 'ar'] as const) {
    const text = words[language];
    const traveler = await another();
    const address = await newPerson();
    await traveler.goto(`/${language}/bookings`);
    await traveler.getByRole('main').getByRole('link', { name: text.signIn }).click();
    await signIn(traveler, address);
    await expect(traveler).toHaveURL(new RegExp(`/${language}/bookings$`));
    const { id: booking } = await send<{ id: string }>(traveler, 'POST', '/bookings', {
      scheduleId: session, adults: 1, children: 0, contactName: 'Amel Test', contactPhone: '20000000', totalAmount: 45_500, cancellationPolicy: 'FLEXIBLE', language,
    }, { 'Idempotency-Key': crypto.randomUUID() });
    // Before the outing there is nothing to review.
    await traveler.goto(`/${language}/bookings/${booking}/review`);
    await expect(traveler.getByText(text.early)).toBeVisible();
    await expect(traveler.getByRole('button', { name: text.send })).toHaveCount(0);
    await expectAccessible(traveler);
    await traveler.goto(`/${language}/bookings/${booking}`);
    await traveler.getByRole('button', { name: text.pay }).click();
    await traveler.getByRole('button', { name: 'Pay', exact: true }).click();
    await expect(traveler.getByText(text.paid)).toBeVisible({ timeout: 20_000 });
    travelers.push({ traveler, language, booking, address });
  }
  letTimePass(session);
  for (const { booking } of travelers) await send(page, 'POST', `/provider/bookings/${booking}/completion`);

  // Each traveler is invited, writes, and sees that the review waits.
  for (const { traveler, language, booking, address } of travelers) {
    const text = words[language];
    expect(await mailTo(address, text.mail)).toContain(`/${language}/bookings/${booking}/review`);
    await traveler.goto(`/${language}/bookings/${booking}`);
    await expect(traveler.getByRole('link', { name: text.write })).toBeVisible();
    await expectAccessible(traveler);
    await traveler.goto(`/${language}/notifications`);
    await traveler.getByRole('link', { name: text.told }).click();
    await expect(traveler).toHaveURL(new RegExp(`/${language}/bookings/${booking}/review$`));
    await traveler.getByRole('radio', { name: text.best }).check();
    await traveler.getByLabel(text.comment).fill(text.text);
    await expectAccessible(traveler);
    await traveler.getByRole('button', { name: text.send }).click();
    await expect(traveler.getByRole('status').filter({ hasText: text.waiting })).toBeVisible();
    await expectAccessible(traveler);
  }
  const visitor = await another();
  await visitor.goto(`/fr/activities/${activity}`);
  await expect(visitor.getByText('Pas encore d’avis.')).toBeVisible();

  // A moderator reads them without any name.
  for (const { language } of travelers) {
    await staff.goto(`/backoffice/${language}/staff/reviews`);
    const line = staff.getByRole('listitem').filter({ hasText: title }).filter({ hasText: words[language].text });
    await expect(async () => {
      await staff.reload();
      await expect(line).toBeVisible({ timeout: 2_000 });
    }).toPass({ timeout: 20_000 });
    await expect(line).not.toContainText('Amel');
    await expectAccessible(staff);
    await line.getByRole('button', { name: language === 'fr' ? 'Accepter' : 'قبول' }).click();
    await expect(line).toHaveCount(0);
  }

  // Everybody sees both, and the search shows the average.
  await visitor.reload();
  await expect(visitor.getByText(words.fr.text)).toBeVisible();
  await expect(visitor.getByText(words.ar.text)).toBeVisible();
  await expect(visitor.getByText(/^Voyageur vérifié · /)).toHaveCount(2);
  await expect(visitor.getByText('Amel')).toHaveCount(0);
  for (const [language, rating] of [['fr', /Note : 4,5 sur 5 · Avis : 2/], ['ar', /4[.,]5 من 5 · عدد التقييمات: 2/]] as const) {
    await expect(async () => {
      await visitor.goto(`/${language}/activities?q=${encodeURIComponent(title)}`);
      await expect(visitor.getByRole('article').filter({ hasText: title }).getByText(rating)).toBeVisible({ timeout: 2_000 });
    }).toPass({ timeout: 30_000 });
    await expectAccessible(visitor);
    await visitor.goto(`/${language}/activities/${activity}`);
    await expect(visitor.getByText(rating).first()).toBeVisible();
    await expectAccessible(visitor);
  }

  // The provider hears of it and answers one, once.
  await page.goto('/backoffice/fr/notifications');
  await page.getByRole('link', { name: 'Vous avez reçu un avis' }).first().click();
  await expect(page.getByRole('heading', { level: 1, name: 'Avis reçus' })).toBeVisible();
  const received = page.getByRole('listitem').filter({ hasText: words.fr.text });
  await received.getByRole('button', { name: 'Répondre' }).click();
  await page.getByRole('dialog').getByLabel('Votre réponse').fill('Merci, revenez au printemps !');
  await expectAccessible(page);
  await page.getByRole('dialog').getByRole('button', { name: 'Répondre' }).click();
  await expect(received.getByText('En vérification')).toBeVisible();
  await expect(received.getByRole('button', { name: 'Répondre' })).toHaveCount(0);
  await expectAccessible(page);
  await page.goto('/backoffice/ar/reviews');
  await expect(page.getByText('قيد المراجعة')).toBeVisible();
  await expectAccessible(page);

  await staff.goto('/backoffice/fr/staff/reviews?status=REPLIES');
  const answer = staff.getByRole('listitem').filter({ hasText: title });
  await expect(answer.getByText('Merci, revenez au printemps !')).toBeVisible();
  await expectAccessible(staff);
  await answer.getByRole('button', { name: 'Accepter' }).click();
  await expect(answer).toHaveCount(0);
  await visitor.goto(`/fr/activities/${activity}/reviews`);
  await expect(visitor.getByText('Merci, revenez au printemps !')).toBeVisible();
  await expectAccessible(visitor);

  // Somebody else reports the Arabic review. It stays online until staff decide.
  await visitor.getByRole('listitem').filter({ hasText: words.ar.text }).getByRole('link', { name: 'Signaler cet avis' }).click();
  await signIn(visitor, await newPerson());
  await expect(visitor).toHaveURL(new RegExp(`/fr/activities/${activity}/reviews$`));
  const reported = visitor.getByRole('listitem').filter({ hasText: words.ar.text });
  await reported.getByRole('button', { name: 'Signaler cet avis' }).click();
  await visitor.getByRole('dialog').getByLabel(/^Expliquez le problème/).fill('Cette personne n’était pas là');
  await expectAccessible(visitor);
  await visitor.getByRole('dialog').getByRole('button', { name: 'Signaler cet avis' }).click();
  await expect(visitor.getByText('Merci. Notre équipe va vérifier.')).toBeVisible();
  await visitor.reload();
  await expect(visitor.getByText(words.ar.text)).toBeVisible();

  await staff.goto('/backoffice/ar/staff/reviews?status=REPORTED');
  await expect(staff.getByText('Cette personne n’était pas là').first()).toBeVisible();
  await expectAccessible(staff);
  await staff.goto('/backoffice/fr/staff/reviews?status=REPORTED');
  const complaint = staff.getByRole('listitem').filter({ hasText: title }).filter({ hasText: words.ar.text });
  await complaint.getByRole('button', { name: 'Retirer l’avis' }).click();
  await staff.getByRole('dialog').getByLabel(/^Motif/).fill('Faux avis');
  await staff.getByRole('dialog').getByRole('button', { name: 'Retirer l’avis' }).click();
  await expect(complaint).toHaveCount(0);
  await visitor.reload();
  await expect(visitor.getByText(words.ar.text)).toHaveCount(0);
  await expect(visitor.getByText('Note : 4 sur 5 · Avis : 1')).toBeVisible();

  // The author sees the state, never the notes of the staff, and can take a review back.
  const [french, arabic] = travelers;
  await arabic!.traveler.goto(`/ar/bookings/${arabic!.booking}/review`);
  await expect(arabic!.traveler.getByText(/لم ينشر فريقنا هذا التقييم/)).toBeVisible();
  await expect(arabic!.traveler.getByText('Faux avis')).toHaveCount(0);
  await expectAccessible(arabic!.traveler);
  await french!.traveler.reload();
  await expect(french!.traveler.getByText(words.fr.online)).toBeVisible();
  await expect(french!.traveler.getByText('Merci, revenez au printemps !')).toBeVisible();
  await french!.traveler.getByRole('button', { name: 'Retirer mon avis' }).click();
  await french!.traveler.getByRole('dialog').getByRole('button', { name: 'Retirer mon avis' }).click();
  await expect(french!.traveler.getByText('Votre avis n’est plus sur le site.')).toBeVisible();
  await expect(french!.traveler.getByRole('button', { name: words.fr.send })).toHaveCount(0);
  await expectAccessible(french!.traveler);
  await expect(async () => {
    await visitor.goto(`/fr/activities/${activity}`);
    await expect(visitor.getByText('Pas encore d’avis.')).toBeVisible({ timeout: 2_000 });
    await expect(visitor.getByText(/Note :/)).toHaveCount(0);
  }).toPass({ timeout: 20_000 });

  // The report was wrong after all: what was taken down can come back, with a reason.
  await staff.goto('/backoffice/ar/staff/reviews?status=REFUSED');
  await expect(complaint.getByText('Faux avis')).toBeVisible();
  await expectAccessible(staff);
  await staff.goto('/backoffice/fr/staff/reviews?status=REFUSED');
  await complaint.getByRole('button', { name: 'Publier l’avis' }).click();
  await staff.getByRole('dialog').getByLabel(/^Motif/).fill('Le voyageur était bien là');
  await staff.getByRole('dialog').getByRole('button', { name: 'Publier l’avis' }).click();
  await expect(complaint).toHaveCount(0);
  await visitor.goto(`/ar/activities/${activity}`);
  await expect(visitor.getByText(words.ar.text)).toBeVisible();
});

import { execFileSync } from 'node:child_process';
import { expect, test, type Page } from '@playwright/test';
import { expectAccessible, mailTo, newPerson, newProvider, openSession, publishActivity, send, signIn, signInAsStaff, tunisianDay } from './people';

test.use({ actionTimeout: 15_000 });

async function signInOn(page: Page, path: string, address: string, secret?: string) {
  await page.goto(path);
  await page.getByRole('main').getByRole('link', { name: /^(Se connecter|تسجيل الدخول)$/ }).click();
  await signIn(page, address, secret);
}

test('a traveler changes their details, closes the account, and a super administrator restores it', async ({ page, browser }) => {
  test.setTimeout(150_000);
  const old = await newPerson('TRAVELER');
  await signInOn(page, '/fr/account', old);
  await page.getByLabel('Prénom').fill('Amélie');
  await page.getByLabel('Langue de nos e-mails').selectOption('AR');
  await page.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(page.getByText(/^Enregistré/)).toBeVisible();
  await page.goto('/ar/account');
  await expect(page.getByLabel('الاسم', { exact: true })).toHaveValue('Amélie');
  await expectAccessible(page);

  // The login server asks for both on its own pages.
  await page.goto('/fr/account');
  await expectAccessible(page);
  await page.getByRole('link', { name: 'Changer le mot de passe' }).click();
  await page.locator('#password-new').fill('Another-password-2');
  await page.locator('#password-confirm').fill('Another-password-2');
  await page.locator('[type=submit]').first().click();
  await expect(page).toHaveURL(/\/fr\/account$/);
  const address = `new-${old}`;
  await page.getByRole('link', { name: 'Changer l’e-mail' }).click();
  await page.locator('#email').fill(address);
  await page.locator('[type=submit]').first().click();
  const mail = await mailTo(address, '');
  await page.goto(/https?:\/\/\S+/.exec(mail)![0]);
  const proceed = page.getByRole('link', { name: /Proceed|Cliquez|Click|continuer/i }).first();
  if (await proceed.isVisible()) await proceed.click();

  // The site asks for the password again, also when somebody is signed in.
  await page.goto('/login?action=login&returnTo=/fr/account/close');
  await page.locator('#password').fill('Another-password-2');
  await page.locator('#kc-login, button[type=submit]').first().click();
  await expect(page).toHaveURL(/\/fr\/account\/close$/);
  await expect(page.getByText(/vos données personnelles sont effacées pour toujours/)).toBeVisible();
  await expectAccessible(page);
  await page.goto('/ar/account/close');
  await expect(page.getByRole('button', { name: 'إغلاق حسابي' })).toBeVisible();
  await expectAccessible(page);
  await page.goto('/fr/account/close');
  await page.getByRole('button', { name: 'Fermer mon compte' }).click();
  await expectAccessible(page);
  await page.getByRole('dialog').getByRole('button', { name: 'Fermer mon compte' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Votre compte est fermé' })).toBeVisible();
  await expect(page.getByRole('navigation').getByRole('link', { name: 'Se connecter' })).toBeVisible();
  await expectAccessible(page);
  await mailTo(address, 'Votre compte est fermé');
  await signInOn(page, '/fr/bookings', address, 'Another-password-2');
  await expect(page).toHaveURL(/\/realms\//);

  const owner = await signInAsStaff(await (await browser.newContext({ viewport: page.viewportSize() })).newPage(), 'SUPER_ADMIN', '/backoffice/fr/super/archive');
  await expectAccessible(owner);
  await owner.getByLabel(/^E-mail complet/).fill(address);
  await owner.getByRole('button', { name: 'Chercher' }).click();
  await expect(owner.getByRole('heading', { name: address })).toBeVisible();
  await expect(owner.getByRole('article').filter({ hasText: address }).getByText('Amélie Test')).toBeVisible();
  expect(owner.url()).not.toContain('example.test');
  await expectAccessible(owner);
  const past = await owner.getByRole('article').filter({ hasText: address }).getByRole('link', { name: 'Voir son historique' }).getAttribute('href');
  const id = new URL(past!, owner.url()).searchParams.get('record');
  await owner.getByRole('button', { name: 'Rétablir' }).click();
  await owner.getByRole('dialog').getByLabel(/^Raison/).fill('Demandé par e-mail');
  await expectAccessible(owner);
  await owner.getByRole('dialog').getByRole('button', { name: 'Rétablir' }).click();
  await expect(owner.getByRole('heading', { name: address })).toHaveCount(0);

  // The login server applies it a few seconds later.
  await expect(async () => {
    await signInOn(page, '/fr/account', address, 'Another-password-2');
    await expect(page.getByLabel('Prénom')).toHaveValue('Amélie', { timeout: 3_000 });
  }).toPass({ timeout: 45_000 });
  await owner.goto(`/backoffice/fr/admin/audit?area=identity&target=${id}`);
  await expect(owner.getByRole('main').getByRole('heading', { level: 2 })).toHaveText(['Compte rétabli', 'Compte fermé par son titulaire']);
  for (const language of ['fr', 'ar'] as const) {
    await owner.goto(`/backoffice/${language}/super/history?area=identity&record=${id}`);
    await expect(owner.getByText('valid_to').first()).toBeVisible();
    await expect(owner.getByRole('main').getByText('Amélie')).toHaveCount(0);
    await owner.locator('summary').first().click();
    await expectAccessible(owner);
  }
});

/** Nobody can book an outing that is over, so this one is moved into the past once it is paid. */
function letTimePass(session: string) {
  expect(session).toMatch(/^[0-9a-f-]{36}$/);
  execFileSync('docker', ['exec', process.env.E2E_POSTGRES ?? 'explore-tunisia-postgres-1', 'psql', '-U', 'etx_admin', '-d', 'booking_db', '-v', 'ON_ERROR_STOP=1', '-c', `
    UPDATE activity_schedule SET start_at = now() - interval '5 hours', end_at = now() - interval '3 hours', booking_closes_at = now() - interval '17 hours' WHERE id = '${session}';
    UPDATE booking SET session_start_at = now() - interval '5 hours', session_end_at = now() - interval '3 hours' WHERE schedule_id = '${session}'`]);
}

test('a provider sees what waits and the figures, and support clears a suspended date', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const title = `Grottes ${Date.now()}`;
  const another = async () => (await browser.newContext({ viewport: page.viewportSize() })).newPage();
  const moderator = await signInAsStaff(await another(), 'MODERATOR', '/backoffice/fr/staff/activities');
  await newProvider(page, moderator);
  await expect(page.getByText('Rien à faire pour le moment.')).toBeVisible();
  await expect(page.getByText('Aucune date à venir.')).toBeVisible();
  await expectAccessible(page);
  const activity = await publishActivity(page, moderator, title);
  const sessions = [await openSession(page, activity, tunisianDay(9), 5), await openSession(page, activity, tunisianDay(10), 4)];

  const traveler = await another();
  const address = await newPerson();
  await signInOn(traveler, '/fr/bookings', address);
  await expect(traveler).toHaveURL(/\/fr\/bookings$/);
  for (const scheduleId of sessions) {
    const { id } = await send<{ id: string }>(traveler, 'POST', '/bookings', {
      scheduleId, adults: 2, children: 0, contactName: 'Amel Test', contactPhone: '20000000', totalAmount: 91_000, cancellationPolicy: 'FLEXIBLE', language: 'fr',
    }, { 'Idempotency-Key': crypto.randomUUID() });
    await traveler.goto(`/fr/bookings/${id}`);
    await traveler.getByRole('button', { name: /^Payer/ }).click();
    await traveler.getByRole('button', { name: 'Pay', exact: true }).click();
    await expect(traveler.getByText('Votre réservation est payée')).toBeVisible({ timeout: 20_000 });
  }
  for (const [language, reason] of [['fr', /réservation payée à venir/], ['ar', /حجز مدفوع قادم/]] as const) {
    await traveler.goto(`/${language}/account/close`);
    await expect(traveler.getByText(reason)).toBeVisible();
    await expect(traveler.getByRole('button', { name: /^(Fermer mon compte|إغلاق حسابي)$/ })).toHaveCount(0);
    await expectAccessible(traveler);
  }

  letTimePass(sessions[0]!);
  for (const [language, task] of [['ar', 'سجّل من حضر'], ['fr', 'Notez qui est venu']] as const) {
    await page.goto(`/backoffice/${language}/overview`);
    await expect(page.getByRole('link', { name: task })).toBeVisible();
    await expect(page.getByRole('link', { name: title })).toBeVisible();
    await expect(page.locator('ol > li')).toHaveCount(7);
    await expectAccessible(page);
  }
  await page.getByRole('link', { name: 'Notez qui est venu' }).click();
  await page.getByRole('button', { name: 'Venu' }).click();
  await expect(page.getByText('Terminée')).toBeVisible();
  await expect(async () => {
    await page.goto('/backoffice/fr/overview');
    await expect(page.getByText('Rien à faire pour le moment.')).toBeVisible({ timeout: 2_000 });
    // The price less the commission of 15%.
    await expect(page.getByRole('listitem').filter({ hasText: 'Total des six mois' })).toContainText(/Gagné : .*77[.,]350/, { timeout: 2_000 });
  }).toPass({ timeout: 30_000 });

  await moderator.goto(`/backoffice/fr/staff/activities/${activity}`);
  await moderator.getByRole('button', { name: 'Suspendre l’activité' }).click();
  await moderator.getByRole('dialog').getByRole('textbox').fill('Bateau à contrôler');
  await moderator.getByRole('dialog').getByRole('button', { name: 'Suspendre l’activité' }).click();
  const support = await signInAsStaff(await another(), 'SUPPORT', '/backoffice/fr/support/suspended');
  // Who paid hears of it at once. The booking stays as it is until somebody decides.
  await mailTo(address, 'Votre activité est suspendue pour le moment');
  for (const [language, told] of [['ar', /^نشاطك معلّق حاليًا/], ['fr', /^Votre activité est suspendue pour le moment/]] as const) {
    await traveler.goto(`/${language}/notifications`);
    await expect(traveler.getByRole('link', { name: told })).toBeVisible();
    await expectAccessible(traveler);
  }
  const line = support.getByRole('listitem').filter({ hasText: title });
  await expect(async () => {
    await support.reload();
    await expect(line).toHaveCount(1, { timeout: 2_000 });
  }).toPass({ timeout: 30_000 });
  await expect(line.getByText('Activité suspendue')).toBeVisible();
  await expectAccessible(support);
  await support.goto('/backoffice/ar/support/suspended');
  await expect(line.getByText('نشاط معلّق')).toBeVisible();
  await expectAccessible(support);
  await support.goto('/backoffice/fr/support/suspended');
  await line.getByRole('link').click();
  await support.getByRole('button', { name: 'Annuler toute la date' }).click();
  await support.getByRole('dialog').getByRole('textbox').fill('Activité suspendue');
  await support.getByRole('dialog').getByRole('button', { name: 'Annuler toute la date' }).click();
  await expect(support.getByText(/^Annulée par l’équipe/)).toBeVisible();
  await support.goto('/backoffice/fr/support/suspended');
  await expect(support.getByRole('heading', { level: 1 })).toBeVisible();
  await expect(line).toHaveCount(0);
});

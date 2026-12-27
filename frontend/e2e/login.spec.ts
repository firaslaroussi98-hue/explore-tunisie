import { expect, test } from '@playwright/test';

test('sign in, use a personal page, sign out', async ({ page, context }) => {
  await page.goto('/fr/bookings');
  await page.getByRole('main').getByRole('link', { name: 'Se connecter' }).click();
  await page.locator('#username').fill('traveler1');
  await page.locator('#password').fill('dev-password');
  await page.locator('#kc-login, button[type=submit]').first().click();

  // Back where the visitor started, with their own (empty) list.
  await expect(page).toHaveURL('/fr/bookings');
  await expect(page.getByText('Vous n’avez pas encore de réservation.')).toBeVisible();

  // The browser holds a protected session cookie and never a token.
  const session = (await context.cookies()).find((cookie) => cookie.name === '__Host-ETX_SESSION');
  expect(session).toMatchObject({ httpOnly: true, secure: true, sameSite: 'Lax' });
  const readable = await page.evaluate(() => JSON.stringify([document.cookie, { ...localStorage }, { ...sessionStorage }]));
  expect(readable).not.toContain('eyJ');
  expect(readable).not.toContain('__Host-ETX_SESSION');

  await page.getByRole('button', { name: 'Se déconnecter' }).click();
  await page.waitForURL(/^http:\/\/localhost:\d+\/(fr|en)/);
  await page.goto('/fr/bookings');
  await expect(page.getByRole('main').getByRole('link', { name: 'Se connecter' })).toBeVisible();
});

test('staff cannot sign in with a password alone', async ({ page }) => {
  await page.goto('/login?returnTo=/backoffice/');
  await page.locator('#username').fill('moderator1');
  await page.locator('#password').fill('dev-password');
  await page.locator('#kc-login, button[type=submit]').first().click();

  // Keycloak asks to set up the second factor; the site is not reached.
  await expect(page.locator('#totp')).toBeVisible();
  const session = await page.request.get('/api/v1/session');
  expect(await session.json()).toMatchObject({ authenticated: false });
});

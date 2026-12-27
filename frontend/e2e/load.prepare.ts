import { mkdirSync, writeFileSync } from 'node:fs';
import { test } from '@playwright/test';
import { newPerson, newProvider, openSession, publishActivity, signIn, signInAsStaff, tunisianDay } from './people';

const people = Number(process.env.LOAD_PEOPLE ?? 50);
const places = Number(process.env.LOAD_PLACES ?? 20);

test(`${people} travelers who want the same ${places} places`, async ({ browser }) => {
  const staff = await (await browser.newContext()).newPage();
  await signInAsStaff(staff, 'MODERATOR', '/backoffice/fr/staff/applications');
  const provider = await (await browser.newContext()).newPage();
  await newProvider(provider, staff);
  const activity = await publishActivity(provider, staff, `Course ${Date.now()}`, 'FLEXIBLE', places);
  const session = await openSession(provider, activity, tunisianDay(10), places);

  const travelers: { session: string; csrf: string }[] = [];
  let phones = 0;
  const signInOne = async () => {
    // An address of their own: so many logins from one address would meet our limit.
    const context = await browser.newContext({ extraHTTPHeaders: { 'X-Forwarded-For': `10.200.0.${++phones}` } });
    const page = await context.newPage();
    await page.goto('/login?returnTo=/fr/bookings');
    await signIn(page, await newPerson());
    await page.waitForURL('**/fr/bookings');
    await page.request.get('/api/v1/session');
    const cookies = await context.cookies();
    const value = (name: string) => cookies.find((cookie) => cookie.name === name)!.value;
    travelers.push({ session: value('__Host-ETX_SESSION'), csrf: value('__Host-XSRF-TOKEN') });
    await context.close();
  };
  await Promise.all(Array.from({ length: 5 }, async () => {
    while (travelers.length < people) await signInOne();
  }));
  mkdirSync('../load', { recursive: true });
  writeFileSync('../load/data.json', JSON.stringify({ activity, session, places, travelers: travelers.slice(0, people) }));
});

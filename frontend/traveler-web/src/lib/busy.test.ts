import { expect, it } from 'vitest';
import { unlessBusy } from './busy.server';

it('answers at once when too many pages are being prepared, and works again afterwards', async () => {
  let finish = () => {};
  const waiting = new Promise<Response>((resolve) => { finish = () => resolve(new Response('page')); });
  const pages = Array.from({ length: 30 }, () => unlessBusy(() => waiting));
  const refused = await unlessBusy(() => waiting);
  expect(refused.status).toBe(503);
  expect(refused.headers.get('Retry-After')).toBe('5');
  finish();
  expect((await Promise.all(pages)).every((answer) => answer.status === 200)).toBe(true);
  expect((await unlessBusy(async () => new Response('page'))).status).toBe(200);
});

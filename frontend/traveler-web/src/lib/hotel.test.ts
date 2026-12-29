import { expect, test, vi } from 'vitest';
import { arrive, carry, forget, remember, remembered } from './hotel';

const [old, now] = ['oldhotel', 'newhotel'];

test('the last link counts, and the question is asked once', () => {
  expect(arrive(null, now, null, null)).toEqual({ code: now, step: 'asking' });
  expect(arrive(null, now, null, old)).toEqual({ code: now, step: 'asking' });
  expect(arrive({ code: old, step: 'visit' }, now, null, null)).toEqual({ code: now, step: 'asking' });
  const refused = { code: now, step: 'visit' } as const;
  expect(arrive(refused, now, null, null)).toBe(refused);
  expect(arrive(refused, null, null, null)).toBe(refused);
  expect(arrive(null, now, null, now), 'agreed before').toEqual({ code: now, step: 'remembered' });
});

test('after a login the answer is still known, and a cookie works by itself', () => {
  expect(arrive(null, null, now, null)).toEqual({ code: now, step: 'visit' });
  expect(arrive(null, null, null, old)).toEqual({ code: old, step: 'remembered' });
  expect(arrive(null, null, null, null)).toBeNull();
  expect(arrive({ code: old, step: 'off' }, null, null, old)?.step).toBe('off');
});

test('strange codes are nobody', () => {
  for (const strange of ['', 'NEWHOTEL', 'short', 'newhotel1', '<script>', 'a b c d ']) expect(arrive(null, strange, strange, null)).toBeNull();
});

test('an address carries the hotel only while nothing else does', () => {
  expect(carry('/fr/activities?q=a', { code: now, step: 'visit' })).toBe(`/fr/activities?q=a&via=${now}`);
  expect(carry(`/ar?hotel=${now}`, { code: now, step: 'visit' })).toBe(`/ar?via=${now}`);
  expect(carry('/fr', { code: now, step: 'asking' })).toBe(`/fr?hotel=${now}`);
  for (const step of ['remembered', 'off'] as const) expect(carry(`/fr?hotel=${now}&q=a`, { code: now, step })).toBe('/fr?q=a');
  expect(carry('/fr', null)).toBe('/fr');
});

test('the cookie holds the code only, for seven days, and can be taken back', () => {
  const written = vi.spyOn(document, 'cookie', 'set').mockImplementation(() => undefined);
  const read = vi.spyOn(document, 'cookie', 'get').mockReturnValue(`a=1; __Host-hotel=${now}; b=2`);
  remember(now);
  expect(written).toHaveBeenLastCalledWith(`__Host-hotel=${now}; Path=/; Max-Age=604800; Secure; SameSite=Lax`);
  expect(remembered()).toBe(now);
  read.mockReturnValue('__Host-hotel=<b>');
  expect(remembered()).toBeNull();
  forget();
  expect(written).toHaveBeenLastCalledWith('__Host-hotel=; Path=/; Max-Age=0; Secure; SameSite=Lax');
});

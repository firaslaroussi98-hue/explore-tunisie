import { afterEach, expect, it, vi } from 'vitest';
import { findPosition, forgetPosition, rounded, visitorPosition } from './position';

afterEach(() => { forgetPosition(); vi.unstubAllGlobals(); });

const browser = (getCurrentPosition: Geolocation['getCurrentPosition']) => vi.stubGlobal('navigator', { geolocation: { getCurrentPosition } });

it('rounds a position before anything else sees it', () => {
  expect(rounded(36.847512, 11.093891)).toBe('36.85,11.09');
  expect(rounded(-0.001, 10)).toBe('0,10');
  expect(rounded(37, -8.999)).toBe('37,-9');
});

it('keeps only the rounded position, and forgets it', async () => {
  browser((done) => done({ coords: { latitude: 36.847512, longitude: 11.093891 } } as GeolocationPosition));
  expect(await findPosition()).toBe('36.85,11.09');
  expect(visitorPosition()).toBe('36.85,11.09');
  forgetPosition();
  expect(visitorPosition()).toBeNull();
});

it('knows nothing when the visitor refuses', async () => {
  browser((_done, refused) => refused?.({ code: 1 } as GeolocationPositionError));
  await expect(findPosition()).rejects.toMatchObject({ code: 1 });
  expect(visitorPosition()).toBeNull();
});

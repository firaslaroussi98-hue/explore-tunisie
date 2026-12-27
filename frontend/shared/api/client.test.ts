import { afterEach, describe, expect, it, vi } from 'vitest';
import { api, ApiError } from './client';

afterEach(() => vi.unstubAllGlobals());

function respond(body: string, status = 200) {
  const fetch = vi.fn().mockImplementation(async () => new Response(status === 204 ? null : body, { status }));
  vi.stubGlobal('fetch', fetch);
  return fetch;
}

describe('api', () => {
  it('sends the CSRF token with writes only, and never an Authorization header', async () => {
    // The test browser runs on http and rightly refuses to store a __Host- cookie.
    const cookie = vi.spyOn(document, 'cookie', 'get').mockReturnValue('other=1; __Host-XSRF-TOKEN=token-1');
    const fetch = respond('{}');

    await api('/notifications/1/read', { method: 'POST', headers: { 'Idempotency-Key': 'k' } });
    await api('/destinations');

    expect(fetch.mock.calls[0]![1].headers).toMatchObject({ 'X-XSRF-TOKEN': 'token-1', 'Idempotency-Key': 'k' });
    expect(fetch.mock.calls[1]![1].headers).not.toHaveProperty('X-XSRF-TOKEN');
    expect(JSON.stringify(fetch.mock.calls)).not.toContain('Authorization');
    cookie.mockRestore();
  });

  it('keeps the stable error code', async () => {
    respond('{"code":"DESTINATION_NOT_FOUND","detail":"…"}', 404);
    await expect(api('/destinations/x')).rejects.toMatchObject({ name: ApiError.name, status: 404, code: 'DESTINATION_NOT_FOUND', facts: { detail: '…' } });
  });

  it('accepts an empty answer and reports an unreachable gateway', async () => {
    respond('', 204);
    await expect(api('/x', { method: 'POST' })).resolves.toBeUndefined();
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('failed')));
    await expect(api('/x')).rejects.toMatchObject({ status: 503 });
  });
});

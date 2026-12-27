// @vitest-environment node
import { describe, expect, it, vi } from 'vitest';
import { api } from '@shared/api/client';
import { contentPolicy } from './policy.server';
import { onBehalfOf } from './visitor.server';

describe('what a page may load', () => {
  it('allows only our files and scripts with the number of this page', () => {
    const scripts = contentPolicy('abc', false).split('; ').find((rule) => rule.startsWith('script-src'));
    expect(scripts).toBe("script-src 'self' 'nonce-abc'");
    expect(contentPolicy('abc', false)).toContain("default-src 'none'");
    expect(contentPolicy('abc', false)).not.toContain('unsafe-eval');
  });
});

describe('calls of the server for a visitor', () => {
  it('keeps two visitors at the same moment apart', async () => {
    const seen: (string | undefined)[] = [];
    vi.stubGlobal('fetch', vi.fn((_: string, init: { headers: Record<string, string> }) => {
      seen.push(init.headers['X-Etx-Visitor']);
      return Promise.resolve(new Response('{}'));
    }));
    const page = (visitor?: string) => onBehalfOf(new Request('http://x/fr', { headers: visitor ? { 'X-Etx-Visitor': visitor } : {} }), async () => {
      await new Promise((done) => setTimeout(done, 5));
      await api('/activities/1/schedules'); // never shared between visitors
    });
    await Promise.all([page('a.1'), page('b.2'), page()]);
    expect(seen.sort()).toEqual(['a.1', 'b.2', undefined]);
    vi.unstubAllGlobals();
  });
});

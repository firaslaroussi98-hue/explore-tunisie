import { afterEach, expect, it, vi } from 'vitest';
import type { AuditEntry } from '@shared/api/types';
import { merge, readLog } from './auditLog';

const entry = (id: string, occurredAt: string): AuditEntry => ({ id, occurredAt, action: 'X', targetType: 'User', targetId: '1' });
const page = (items: AuditEntry[], totalElements = items.length) => ({ items, page: 0, totalPages: 1, totalElements });
afterEach(() => vi.unstubAllGlobals());

it('puts the logs of several services in one order, whatever the length of the times', () => {
  const { entries, after } = merge([
    { area: 'identity', page: page([entry('b', '2026-12-27T10:00:00.85Z'), entry('a', '2026-12-27T10:00:00Z')]) },
    { area: 'payment', page: page([entry('d', '2026-12-27T10:00:01Z'), entry('c', '2026-12-27T10:00:00.850Z'), entry('e', '2026-12-27T10:00:00.8499Z')]) },
  ]);
  expect(entries.map(({ id }) => id)).toEqual(['d', 'c', 'b', 'e', 'a']);
  expect(entries[0]!.area).toBe('payment');
  expect(after).toBeUndefined();
});

it('continues after the last entry that is shown, never after one that is not', () => {
  const many = (prefix: string, minute: number) => Array.from({ length: 20 }, (_, index) => entry(`${prefix}${index}`, `2026-12-27T10:${minute}:${59 - index}Z`));
  const { entries, after } = merge([{ area: 'identity', page: page(many('new', 30), 50) }, { area: 'payment', page: page(many('old', 10), 20) }]);
  expect(entries.every(({ id }) => id.startsWith('new'))).toBe(true);
  expect(after).toEqual({ time: '2026-12-27T10:30:40Z', id: 'new19' });
});

it('says which service did not answer, and fails only when none did', async () => {
  vi.stubGlobal('document', { cookie: '' });
  vi.stubGlobal('fetch', vi.fn((url: string) => Promise.resolve(url.includes('payment')
    ? new Response('{}', { status: 503 }) : new Response(JSON.stringify(page([entry('a', '2026-12-27T10:00:00Z')]))))));
  const log = await readLog(['identity', 'payment'], {}, { time: '2026-12-28T10:00:00Z', id: 'z' });
  expect(log.missing).toEqual(['payment']);
  expect(log.entries).toHaveLength(1);
  expect(vi.mocked(fetch).mock.calls[0]![0]).toContain('afterTime=2026-12-28T10%3A00%3A00Z&afterId=z');
  await expect(readLog(['payment'], {})).rejects.toThrow();
});

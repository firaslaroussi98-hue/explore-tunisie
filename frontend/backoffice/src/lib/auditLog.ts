import { api } from '@shared/api/client';
import type { AuditEntry, Page } from '@shared/api/types';
import type { Area } from './areas';

export type LogEntry = AuditEntry & { area: Area };
export interface LogPart {
  entries: LogEntry[];
  /** The last entry shown: older ones follow it. Missing at the end. */
  after?: { time: string; id: string };
  /** These did not answer, so their entries are missing here. */
  missing: Area[];
}

const size = 20;

/** "…45.8Z" and "…45.853Z" have a different length, so the times cannot be compared as they come. */
function sortable({ occurredAt, id }: AuditEntry): string {
  const [, seconds = '', fraction = ''] = /^(.*?)(?:\.(\d+))?Z$/.exec(occurredAt) ?? [];
  return `${seconds}.${fraction.padEnd(9, '0')} ${id}`;
}

/** Newest first, in the order of the services. */
export function merge(parts: { area: Area; page: Page<AuditEntry> }[]): Pick<LogPart, 'entries' | 'after'> {
  const all = parts.flatMap(({ area, page }) => page.items.map((entry) => ({ ...entry, area })))
    .sort((a, b) => (sortable(a) < sortable(b) ? 1 : -1));
  const entries = all.slice(0, size);
  const last = entries.at(-1);
  const more = all.length > size || parts.some(({ page }) => page.totalElements > page.items.length);
  return { entries, after: more && last ? { time: last.occurredAt, id: last.id } : undefined };
}

/** Every service keeps its own log. This reads the next entries of several as one list; a service that is down does not hide the others. */
export async function readLog(areas: readonly Area[], filter: Record<string, string>, after?: LogPart['after']): Promise<LogPart> {
  const query = new URLSearchParams({ ...filter, ...(after && { afterTime: after.time, afterId: after.id }), size: String(size) });
  const answers = await Promise.allSettled(areas.map((area) => api<Page<AuditEntry>>(`/admin/audit-log/${area}-service?${query}`)));
  const found: Parameters<typeof merge>[0] = [];
  const missing: Area[] = [];
  let failure: unknown;
  answers.forEach((answer, index) => {
    if (answer.status === 'fulfilled') found.push({ area: areas[index]!, page: answer.value });
    else { missing.push(areas[index]!); failure = answer.reason; }
  });
  if (found.length === 0) throw failure;
  return { ...merge(found), missing };
}

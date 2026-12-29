import { ApiError, siteServer } from '@shared/api/client';

const keepFor = 1_000;
const most = 500;
/** Never the free places of a date: they change with every booking. */
const kept = /^\/(categories|regions|destinations|activities|providers)(?!.*\/schedules)/;
const answers = new Map<string, { until: number; answer: Promise<unknown> }>();

/**
 * Pages show public data only, the same for everybody, so for one second they are shared: many visitors at once ask the services once.
 * A failure is never kept. The limit of one visitor (429) is not given to another.
 */
export function share<T>(path: string, ask: () => Promise<T>, now = Date.now()): Promise<T> {
  if (!kept.test(path)) return ask();
  const known = answers.get(path);
  if (known && known.until > now) return (known.answer as Promise<T>).catch((error) => {
    if (error instanceof ApiError && error.status === 429) return ask();
    throw error;
  });
  const answer = ask();
  answers.delete(path);
  answers.set(path, { until: now + keepFor, answer });
  if (answers.size > most) answers.delete(answers.keys().next().value!);
  answer.catch(() => { if (answers.get(path)?.answer === answer) answers.delete(path); });
  return answer;
}

siteServer.answer = share;

import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { ProviderSession } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { byDay, dayOf, formatDay, formatMonth, formatTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from '../components/Loaded';
import { addDays, addMonths, daysOf, monthOr, weekday } from '../lib/month';

const columns = ['md:col-start-1', 'md:col-start-2', 'md:col-start-3', 'md:col-start-4', 'md:col-start-5', 'md:col-start-6', 'md:col-start-7'];

/** A month: a grid on a wide screen, and on a phone only the days that have something. */
export function SessionsPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const [search] = useSearchParams();
  const [today] = useState(() => dayOf(Date.now()));
  const month = monthOr(search.get('month'), today.slice(0, 7));
  const days = daysOf(month);
  const path = `/provider/schedules?from=${days[0]}&to=${days.at(-1)}`;
  const query = useQuery({ queryKey: ['/provider/schedules', month], queryFn: () => api<ProviderSession[]>(path) });
  const monday = addDays(days[0]!, 1 - weekday(days[0]!));
  return (
    <>
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <h1 className="text-4xl">{t('nav.sessions')}</h1>
        <Link className="button" to="new">{t('sessions.new')}</Link>
      </div>
      <nav className="mb-6 flex items-center gap-3" aria-label={t('sessions.month')}>
        <Link className="button-quiet" to={`?month=${addMonths(month, -1)}`}>{t('common.previous')}</Link>
        <h2 className="flex-1 text-center text-xl md:min-w-44 md:flex-none first-letter:uppercase" aria-live="polite">{formatMonth(month, language)}</h2>
        <Link className="button-quiet" to={`?month=${addMonths(month, 1)}`}>{t('common.next')}</Link>
      </nav>
      <Loaded query={query}>
        {(sessions) => {
          const sessionsOf = byDay(sessions);
          return (
            <>
              {sessions.length === 0 && <div className="mb-6"><Notice>{t('sessions.empty')}</Notice></div>}
              <div aria-hidden="true" className="hidden grid-cols-7 gap-px pb-1 text-sm text-muted md:grid">
                {[0, 1, 2, 3, 4, 5, 6].map((index) => <span key={index} className="px-2">{formatDay(addDays(monday, index), language, 'short').split(/[\s,،]/)[0]}</span>)}
              </div>
              <ol className="md:grid md:grid-cols-7 md:gap-px md:border md:border-line md:bg-line">
                {days.map((day, index) => {
                  const own = sessionsOf.get(day) ?? [];
                  return (
                    <li key={day} className={`${index === 0 ? columns[weekday(day) - 1] : ''} ${own.length ? 'border-t border-line py-4 md:border-0' : 'hidden md:block'} min-w-0 bg-foam md:min-h-28 md:p-2`}>
                      <h3 className={`mb-2 ${day === today ? 'font-semibold underline decoration-sun decoration-2 underline-offset-4' : 'font-normal'}`}>
                        <span className="inline-block first-letter:uppercase md:sr-only">{formatDay(day, language)}</span>
                        <span aria-hidden="true" className="hidden md:inline">{Number(day.slice(8))}</span>
                      </h3>
                      <ul className="space-y-1">
                        {own.map((session) => <li key={session.id}><Session session={session} /></li>)}
                      </ul>
                      {day >= today && (
                        <Link className="mt-1 hidden min-h-6 items-center text-sm text-sea underline underline-offset-4 md:inline-flex" to={`new?day=${day}`}
                              aria-label={t('sessions.addOn', { day: formatDay(day, language) })}>{t('sessions.add')}</Link>
                      )}
                    </li>
                  );
                })}
              </ol>
            </>
          );
        }}
      </Loaded>
    </>
  );
}

function Session({ session }: { session: ProviderSession }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const open = session.status === 'OPEN' && session.activityAvailable;
  return (
    <Link to={session.id} className={`block min-h-11 rounded-md border-s-4 bg-white px-3 py-2 hover:underline md:px-2 md:text-sm ${open ? 'border-sea' : 'border-line text-muted'}`}>
      <span className="font-medium">{formatTime(session.startAt, language)}</span>{' '}
      <span dir="auto" className="wrap-break-word">{session.activityTitle}</span>
      <span className="block text-sm">
        {session.status === 'OPEN' ? t('sessions.taken', { reserved: session.reserved, capacity: session.capacity }) : t(`status.session.${session.status}`)}
      </span>
    </Link>
  );
}

import { useInfiniteQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { Euros } from '@/components/Euros';
import { api } from '@shared/api/client';
import type { Schedule } from '@shared/api/types';
import { byDay, dayOf, formatDay, formatMoney, formatTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

const daysAtOnce = 7;

/** Days with their times. A time without free places stays visible, so nobody looks for it in vain. */
export function ActivityDates({ activityId, price, schedules: first }: { activityId: string; price: number; schedules: Schedule[] }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const [shown, setShown] = useState(daysAtOnce);
  // The service sends 200 sessions at a time; the next ones are asked for from the last day.
  const more = useInfiniteQuery({
    queryKey: ['schedules', activityId],
    queryFn: ({ pageParam }) => api<Schedule[]>(`/activities/${activityId}/schedules?from=${pageParam}`),
    initialPageParam: '', initialData: { pages: [first], pageParams: [''] }, enabled: false, retry: false,
    getNextPageParam: (last) => (last.length < 200 ? undefined : dayOf(last.at(-1)!.startAt)),
  });
  const days = [...byDay([...new Map(more.data.pages.flat().map((session) => [session.id, session])).values()])];
  return (
    <>
      <ul>
        {days.slice(0, shown).map(([day, sessions]) => (
          <li key={day} className="border-t border-line py-5">
            <h3 className="mb-3 text-lg first-letter:uppercase">{formatDay(day, language)}</h3>
            <ul className="flex flex-wrap gap-3">
              {sessions.map((session) => {
                const content = (
                  <>
                    <span className="block text-lg font-medium">{formatTime(session.startAt, language)}</span>
                    <span className="block text-sm">
                      {session.remainingCapacity > 0 ? t('activity.places', { places: session.remainingCapacity }) : t('activity.full')}
                    </span>
                    {session.priceAmount < price && <span className="block text-sm font-medium">{formatMoney(session.priceAmount, session.priceCurrency, language)} <Euros of={session.priceAmount} className="font-normal" /></span>}
                  </>
                );
                const box = 'block min-w-36 rounded-sm border px-4 py-3';
                return (
                  <li key={session.id}>
                    {session.remainingCapacity > 0
                      ? <Link rel="nofollow" className={`${box} border-sea text-sea hover:bg-surf`} to={`/${language}/activities/${activityId}/book/${session.id}`}>{content}</Link>
                      : <span className={`${box} border-line text-muted`}>{content}</span>}
                  </li>
                );
              })}
            </ul>
          </li>
        ))}
      </ul>
      {more.isError && <p role="alert" className="mt-4">{t('error.unavailable')}</p>}
      {(days.length > shown || more.hasNextPage) && (
        <button type="button" className="button-quiet mt-4" disabled={more.isFetching} onClick={() => {
          if (days.length <= shown + daysAtOnce && more.hasNextPage) void more.fetchNextPage();
          setShown(shown + daysAtOnce);
        }}>{t('activity.moreDates')}</button>
      )}
    </>
  );
}

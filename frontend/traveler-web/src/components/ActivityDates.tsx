import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { Schedule } from '@shared/api/types';
import { byDay, formatDay, formatMoney, formatTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

const daysAtOnce = 7;

/** Days with their times. A time without free places stays visible, so nobody looks for it in vain. */
export function ActivityDates({ activityId, price, schedules }: { activityId: string; price: number; schedules: Schedule[] }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const [shown, setShown] = useState(daysAtOnce);
  const days = [...byDay(schedules)];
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
                    {session.priceAmount < price && <span className="block text-sm font-medium">{formatMoney(session.priceAmount, session.priceCurrency, language)}</span>}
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
      {days.length > shown && (
        <button type="button" className="button-quiet mt-4" onClick={() => setShown(shown + daysAtOnce)}>{t('activity.moreDates')}</button>
      )}
    </>
  );
}

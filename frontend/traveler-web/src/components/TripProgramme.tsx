import { useTranslation } from 'react-i18next';
import type { ActivityText, Trip } from '@shared/api/types';
import { directionOf, type Language } from '@shared/languages';

/** What happens on each day of a trip with nights, what is served, and where people sleep. */
export function TripProgramme({ trip, text, written }: { trip: Trip; text: ActivityText | undefined; written: Language }) {
  const { t } = useTranslation();
  const inWritten = { lang: written, dir: directionOf(written) };
  return (
    <section className="mt-14 max-w-2xl">
      <h2 className="display text-3xl">{t('trip.programme')}</h2>
      <ol className="mt-5 space-y-6 border-s-2 border-sun ps-6">
        {trip.meals.map((served, index) => (
          <li key={index}>
            <h3 className="text-xl">{t('trip.day', { day: index + 1 })}</h3>
            <p className="mt-1 whitespace-pre-line" {...inWritten}>{text?.programme?.[index]}</p>
            {served.length > 0 && (
              <p className="mt-1 text-sm text-muted">{t('trip.included', { meals: (['BREAKFAST', 'LUNCH', 'DINNER'] as const).filter((meal) => served.includes(meal)).map((meal) => t(`trip.meal.${meal}`)).join(' · ') })}</p>
            )}
          </li>
        ))}
      </ol>
      {text?.lodging && (
        <>
          <h3 className="mt-8 text-xl">{t('trip.lodging')}</h3>
          <p className="mt-1 whitespace-pre-line" {...inWritten}>{text.lodging}</p>
        </>
      )}
    </section>
  );
}

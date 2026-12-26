import { useTranslation } from 'react-i18next';
import { SeaChart } from '@shared/components/SeaChart';
import { textFor } from '@shared/activity';
import type { ActivitySummary } from '@shared/api/types';
import { isOnChart, type Place } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';

/** Numbered like the list next to it. Whatever is not on the chart is still in the list. */
export function ActivityChart({ place, activities }: { place: Place; activities: ActivitySummary[] }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const marks = activities.flatMap(({ id, latitude, longitude, texts, originalLanguage }, index) => {
    if (latitude == null || longitude == null || !isOnChart(place, latitude, longitude)) return [];
    const title = textFor(texts, originalLanguage, language).text?.title ?? '';
    return [{ id, latitude, longitude, number: index + 1, label: `${index + 1}. ${title}`, to: `/${language}/activities/${id}` }];
  });
  return (
    <section aria-label={t('chart.title')}>
      <SeaChart place={place} language={language} marks={marks} />
      <p className="mt-1 text-xs text-muted">{t(marks.length > 0 ? 'chart.approximate' : 'chart.nothing')}</p>
    </section>
  );
}

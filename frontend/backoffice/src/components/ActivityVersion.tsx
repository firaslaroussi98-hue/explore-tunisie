import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { pageLanguage, spokenLanguage, textLanguages } from '@shared/activity';
import type { ActivityContent, ActivityText, Photo } from '@shared/api/types';
import { formatDuration, formatLength, formatMoney, formatPeriod } from '@shared/format';
import { directionOf, languageNames } from '@shared/languages';
import { nameOf } from '@shared/names';
import { useLanguage } from '@shared/useLanguage';
import { textFields, tripFields } from '../lib/activityForm';
import { useCancellation } from '../lib/useCancellation';
import { useChoices } from './ActivityFacts';

interface Props {
  content: ActivityContent;
  photos: Photo[];
  /** The public version. What differs from it is shown next to it. */
  before?: ActivityContent;
}

/** A version to read, for its provider and for the staff. */
export function ActivityVersion({ content, photos, before }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { categories, destinations } = useChoices();
  const cancellation = useCancellation();
  /** The lists only have what can still be chosen. */
  const hidden = (loaded: unknown, id: string | undefined) => (loaded && id ? t('activity.hiddenChoice') : undefined);
  const byDay = (days: readonly string[] | null | undefined) => days?.map((text, index) => `${t('activity.day', { day: index + 1 })}: ${text}`).join('\n');
  const facts: [string, (version: ActivityContent) => string | undefined][] = [
    ['categoryId', (version) => {
      const category = categories.data?.find((one) => one.id === version.categoryId);
      return category ? nameOf(category, language) : hidden(categories.data, version.categoryId);
    }],
    ['destinationId', (version) => {
      const destination = destinations.data?.find((one) => one.id === version.destinationId);
      return destination ? nameOf(destination, language) : hidden(destinations.data, version.destinationId);
    }],
    ['duration', (version) => version.durationMinutes && formatDuration(version.durationMinutes, language) || undefined],
    ['nights', (version) => version.trip ? formatLength(0, version.trip.nights, language) : undefined],
    ['meals', (version) => version.trip ? byDay(version.trip.meals?.map((served) => [...served].map((meal) => t(`activity.meal.${meal}`)).join(', ') || '—')) : undefined],
    ['group', (version) => version.minParticipants && version.maxParticipants
      ? t('activity.people', { min: version.minParticipants, max: version.maxParticipants }) : undefined],
    ['price', (version) => version.priceAmount ? formatMoney(version.priceAmount, 'TND', language) : undefined],
    ['languages', (version) => version.languages.map((code) => spokenLanguage(code, language)).sort().join(', ') || undefined],
    // Not in the editor, but the API accepts them and they become public.
    ['tags', (version) => [...version.tags ?? []].sort().join(', ') || undefined],
    ['position', (version) => version.latitude == null ? undefined : `${version.latitude}, ${version.longitude}`],
    ['originalLanguage', (version) => languageNames[pageLanguage(version.originalLanguage)]],
    ['cancellationPolicy', (version) => version.cancellationPolicy && cancellation(version.cancellationPolicy)],
    ['notice', (version) => version.bookingNoticeHours ? t('activity.beforeStart', { period: formatPeriod(version.bookingNoticeHours, language) }) : undefined],
    ['pickup', (version) => version.pickup?.map(({ place, minutesBefore }) => t('activity.pickupLine', { place, minutes: minutesBefore })).join('\n') || undefined],
  ];
  const read = (text: ActivityText | undefined, name: keyof ActivityText) => (name === 'programme' ? byDay(text?.programme) : text?.[name]);
  const gallery = (version: ActivityContent) => version.photos.length === 0 ? undefined : (
    <ul className="grid grid-cols-2 gap-3 sm:grid-cols-3">
      {version.photos.map((id, index) => {
        const photo = photos.find((one) => one.id === id);
        const alt = t('activity.photo', { number: index + 1 });
        return (
          <li key={id}>
            {photo ? <a href={photo.large} target="_blank" rel="noreferrer"><img src={photo.small} alt={alt} className="aspect-4/3 w-full rounded-md object-cover" /></a> : alt}
          </li>
        );
      })}
    </ul>
  );
  return (
    <div className="space-y-10">
      <dl className="space-y-4">
        {facts.map(([name, value]) => (
          <Field key={name} label={t(`activity.fact.${name}`)} value={value(content)} before={before && value(before)} compare={!!before} />
        ))}
        <Field label={t('activity.photos')} value={gallery(content)} before={before && gallery(before)} compare={!!before}
               same={before?.photos.join() === content.photos.join()} />
      </dl>
      {textLanguages.filter((one) => content.texts[one] ?? before?.texts[one]).map((one) => {
        const written = pageLanguage(one);
        return (
          <section key={one}>
            <h2 className="mb-4 text-2xl">
              <span lang={written}>{languageNames[written]}</span>
              {one === content.originalLanguage && <span className="text-base font-light text-muted"> · {t('activity.translation.original')}</span>}
            </h2>
            <dl className="space-y-4">
              {[...textFields, ...tripFields].map(({ name }) => (
                <Field key={name} label={t(`activity.text.${name}`)} value={read(content.texts[one], name)} before={read(before?.texts[one], name)}
                       compare={!!before} lang={written} />
              ))}
            </dl>
          </section>
        );
      })}
    </div>
  );
}

interface FieldProps {
  label: string;
  value: ReactNode;
  before: ReactNode;
  compare: boolean;
  same?: boolean;
  lang?: 'fr' | 'ar' | 'en';
}

function Field({ label, value, before, compare, same = value === before, lang }: FieldProps) {
  const { t } = useTranslation();
  if (!value && !before) return null;
  const text = (content: ReactNode) => (
    <div className="whitespace-pre-line break-words" lang={lang} dir={lang && directionOf(lang)}>{content ?? '—'}</div>
  );
  return (
    <div className={compare && !same ? 'border-s-4 border-sun ps-4' : undefined}>
      <dt className="text-sm text-muted">
        {label}
        {/* The space also keeps Arabic letters from joining. */}
        {compare && !same && <>{' '}<strong className="font-medium text-ink">{t('activity.changed')}</strong></>}
      </dt>
      {compare && !same ? (
        <dd className="mt-1 grid gap-4 md:grid-cols-2">
          <div><p className="text-sm text-muted">{t('activity.nowPublic')}</p>{text(before)}</div>
          <div><p className="text-sm text-muted">{t('activity.proposed')}</p>{text(value)}</div>
        </dd>
      ) : <dd>{text(value)}</dd>}
    </div>
  );
}

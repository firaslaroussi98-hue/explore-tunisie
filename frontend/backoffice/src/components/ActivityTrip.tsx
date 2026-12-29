import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { api } from '@shared/api/client';
import type { ProviderProfile } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { formatPeriod } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { maxNights, maxPickupPlaces, meals, nightsOf, notices, perDay, type ActivityForm } from '../lib/activityForm';

interface Props {
  form: ActivityForm;
  onChange: (change: Partial<ActivityForm>) => void;
}

const whole = { type: 'number', inputMode: 'numeric', step: 1, dir: 'ltr', className: 'input' } as const;

/** The nights of a trip, with the meals of each day. */
export function ActivityNights({ form, onChange }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const nights = nightsOf(form);
  const profile = useQuery({ queryKey: ['/provider/profile'], queryFn: () => api<ProviderProfile>('/provider/profile'), enabled: nights > 0, retry: false });
  const minutes = (Number(form.hours) || 0) * 60 + (Number(form.minutes) || 0);
  const back = 8 * 60 + minutes;
  const days = perDay(form, form.meals, []);
  const time = [Math.floor(back / 60) % 24, back % 60].map((part) => String(part).padStart(2, '0')).join(':');
  return (
    <>
      <label className="block">
        <span className="mb-1 block">{t('activity.fact.nights')}</span>
        <input {...whole} name="nights" min={0} max={maxNights} value={form.nights} onChange={(event) => onChange({ nights: event.target.value })} aria-describedby="nights-hint" />
        <span id="nights-hint" className="text-sm text-muted">{t('activity.nightsHint')}</span>
      </label>
      {nights > 0 && (
        <>
          {profile.data && !profile.data.staysAllowed && (
            <Notice>{t('activity.nightsNeedLicence')}{' '}<Link className="text-sea underline" to={`/${language}/stays`}>{t('stays.title')}</Link></Notice>
          )}
          {minutes > 0 && <p role="status" className="text-sm text-muted">{t('activity.returns', { day: Math.floor(back / (24 * 60)) + 1, time })}</p>}
          <div className="space-y-3">
            <p>{t('activity.fact.meals')}</p>
            {days.map((served, index) => (
              <fieldset key={index} className="flex flex-wrap items-center gap-x-6 border-t border-line pt-2">
                <legend className="float-start min-w-20">{t('activity.day', { day: index + 1 })}</legend>
                {meals.map((meal) => (
                  <label key={meal} className="flex min-h-11 items-center gap-2">
                    <input type="checkbox" className="size-5 accent-sea" checked={served.includes(meal)}
                           onChange={(event) => onChange({ meals: days.map((all, one) => (one !== index ? all
                             : meals.filter((other) => (other === meal ? event.target.checked : all.includes(other))))) })} />
                    {t(`activity.meal.${meal}`)}
                  </label>
                ))}
              </fieldset>
            ))}
          </div>
        </>
      )}
    </>
  );
}

/** How late people may still book. Dates that are already open keep their own limit. */
export function ActivityNotice({ form, onChange }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const choices: number[] = [...notices];
  const other = Number(form.notice);
  if (other && !choices.includes(other)) choices.push(other);
  return (
    <label className="block">
      <span className="mb-1 block">{t('activity.fact.notice')}</span>
      <select name="notice" value={form.notice || String(notices[0])} className="input" aria-describedby="notice-hint"
              onChange={(event) => onChange({ notice: event.target.value === String(notices[0]) ? '' : event.target.value })}>
        {choices.sort((a, b) => a - b).map((hours) => <option key={hours} value={hours}>{t('activity.beforeStart', { period: formatPeriod(hours, language) })}</option>)}
      </select>
      <span id="notice-hint" className="text-sm text-muted">{t('activity.noticeHint')}</span>
    </label>
  );
}

export function ActivityPickup({ form: { pickup }, onChange }: Props) {
  const { t } = useTranslation();
  const change = (index: number, update: Partial<ActivityForm['pickup'][number]>) =>
    onChange({ pickup: pickup.map((one, other) => (other === index ? { ...one, ...update } : one)) });
  return (
    <fieldset className="space-y-3">
      <legend>{t('activity.fact.pickup')} <span className="text-muted">· {t('common.optional')}</span></legend>
      <p className="text-sm text-muted">{t('activity.pickupHint')}</p>
      {pickup.map(({ place, minutesBefore }, index) => (
        <div key={index} className="flex flex-wrap items-end gap-3 border-t border-line pt-3">
          <label className="flex-1 basis-48"><span className="mb-1 block">{t('activity.pickupPlace')}</span>
            <input required maxLength={120} dir="auto" value={place} onChange={(event) => change(index, { place: event.target.value })} className="input" />
          </label>
          <label className="basis-40"><span className="mb-1 block">{t('activity.pickupMinutes')}</span>
            <input {...whole} required min={0} max={720} value={minutesBefore} onChange={(event) => change(index, { minutesBefore: event.target.value })} />
          </label>
          <button type="button" className="button-quiet" onClick={() => onChange({ pickup: pickup.filter((_, other) => other !== index) })}>
            {t('activity.pickupRemove')}<span className="sr-only"> <bdi>{place}</bdi></span>
          </button>
        </div>
      ))}
      {pickup.length < maxPickupPlaces && (
        <button type="button" className="button-quiet" onClick={() => onChange({ pickup: [...pickup, { place: '', minutesBefore: '' }] })}>{t('activity.pickupAdd')}</button>
      )}
    </fieldset>
  );
}

import { useTranslation } from 'react-i18next';
import { SeaChart } from '@shared/components/SeaChart';
import { isOnChart, placeOf } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';
import { useChoices } from './ActivityFacts';
import type { ActivityForm } from '../lib/activityForm';

interface Props {
  form: ActivityForm;
  onChange: (change: Partial<ActivityForm>) => void;
}

/** Click the chart or type degrees: both write the same two fields, so the chart is never the only way. */
export function ActivityPosition({ form, onChange }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { destinations } = useChoices();
  const place = placeOf(destinations.data?.find(({ id }) => id === form.destinationId)?.slug);
  const [latitude, longitude] = [form.latitude, form.longitude].map((value) => (value.trim() ? Number(value) : NaN)) as [number, number];
  const known = Number.isFinite(latitude) && Number.isFinite(longitude);
  const degrees = (name: 'latitude' | 'longitude', other: 'latitude' | 'longitude', limit: number) => (
    <label className="flex-1 basis-32">
      <span className="mb-1 block">{t(`activity.fact.${name}`)}</span>
      <input name={name} type="number" step="any" min={-limit} max={limit} inputMode="decimal" dir="ltr" className="input" value={form[name]}
             required={form[other].trim() !== ''} onChange={(event) => onChange({ [name]: event.target.value })} />
    </label>
  );
  return (
    <fieldset>
      <legend className="mb-1">{t('activity.fact.position')}</legend>
      <p className="mb-3 text-sm text-muted">{t(place ? 'activity.positionHint' : 'activity.positionHintNoChart')}</p>
      {place && (
        <SeaChart place={place} language={language}
                  marks={known ? [{ id: 'position', latitude, longitude, label: t('activity.fact.position') }] : []}
                  onPick={(pickedLatitude, pickedLongitude) => onChange({ latitude: String(pickedLatitude), longitude: String(pickedLongitude) })} />
      )}
      {place && known && !isOnChart(place, latitude, longitude) && <p role="status" className="mt-2">{t('activity.positionOutside')}</p>}
      <div className="mt-3 flex flex-wrap items-end gap-4">
        {degrees('latitude', 'longitude', 90)}
        {degrees('longitude', 'latitude', 180)}
        {(form.latitude || form.longitude) && (
          <button type="button" className="button-quiet" onClick={() => onChange({ latitude: '', longitude: '' })}>{t('activity.positionRemove')}</button>
        )}
      </div>
    </fieldset>
  );
}

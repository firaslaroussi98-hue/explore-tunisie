import { useQuery } from '@tanstack/react-query';
import type { InputHTMLAttributes } from 'react';
import { useTranslation } from 'react-i18next';
import { spokenLanguage } from '@shared/activity';
import { api } from '@shared/api/client';
import type { Category, Destination } from '@shared/api/types';
import { nameOf } from '@shared/names';
import { useLanguage } from '@shared/useLanguage';
import { ActivityNights, ActivityNotice, ActivityPickup } from './ActivityTrip';
import { ActivityPosition } from './ActivityPosition';
import { useCancellation } from '../lib/useCancellation';
import { nightsOf, policies, spokenLanguages, type ActivityForm } from '../lib/activityForm';

interface Props {
  form: ActivityForm;
  onChange: (change: Partial<ActivityForm>) => void;
}

/** Reference data hardly changes while somebody works here. */
export function useChoices() {
  const staleTime = 10 * 60_000;
  const categories = useQuery({ queryKey: ['/categories'], queryFn: () => api<Category[]>('/categories'), staleTime });
  const destinations = useQuery({ queryKey: ['/destinations'], queryFn: () => api<Destination[]>('/destinations'), staleTime });
  return { categories, destinations };
}

export function ActivityFacts({ form, onChange }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { categories, destinations } = useChoices();
  const cancellation = useCancellation();
  const field = (name: 'hours' | 'minutes' | 'minParticipants' | 'maxParticipants' | 'price', rules: InputHTMLAttributes<HTMLInputElement>) => (
    <label className="flex-1 basis-28">
      <span className="mb-1 block">{t(`activity.fact.${name}`)}</span>
      <input name={name} value={form[name]} onChange={(event) => onChange({ [name]: event.target.value })} dir="ltr" className="input" {...rules} />
    </label>
  );
  const select = (name: 'categoryId' | 'destinationId', choices: (Category | Destination)[] | undefined) => (
    <label className="block">
      <span className="mb-1 block">{t(`activity.fact.${name}`)}</span>
      <select name={name} required value={form[name]} onChange={(event) => onChange({ [name]: event.target.value })} className="input">
        <option value="" disabled>{t('common.choose')}</option>
        {/* Without it the field counts as empty until the list arrives, and nothing can be sent. */}
        {!choices && form[name] && <option value={form[name]}>{t('common.loading')}</option>}
        {/* An administrator hid it since. Without this line the browser would show the first choice as if it were chosen. */}
        {choices && form[name] && !choices.some(({ id }) => id === form[name]) && <option value={form[name]}>{t('activity.hiddenChoice')}</option>}
        {choices?.map((choice) => <option key={choice.id} value={choice.id}>{nameOf(choice, language)}</option>)}
      </select>
    </label>
  );
  const whole = { type: 'number', inputMode: 'numeric', step: 1 } as const;
  return (
    <section className="space-y-5">
      <h2 className="text-2xl">{t('activity.facts')}</h2>
      {select('categoryId', categories.data)}
      {select('destinationId', destinations.data)}
      <ActivityPosition form={form} onChange={onChange} />
      <div className="flex flex-wrap gap-4">
        {field('hours', { ...whole, min: 0, max: 719 })}
        {field('minutes', { ...whole, min: 0, max: 59 })}
      </div>
      <ActivityNights form={form} onChange={onChange} />
      <div className="flex flex-wrap gap-4">
        {field('minParticipants', { ...whole, min: 1, max: 500 })}
        {field('maxParticipants', { ...whole, min: Number(form.minParticipants) || 1, max: 500 })}
      </div>
      {field('price', { type: 'text', inputMode: 'decimal', pattern: '\\d{1,5}([.,]\\d{1,3})?', title: t('activity.priceFormat') })}
      <fieldset>
        <legend className="mb-1">{t('activity.fact.languages')}</legend>
        <div className="flex flex-wrap gap-x-6">
          {spokenLanguages.map((code) => (
            <label key={code} className="flex min-h-11 items-center gap-2">
              <input type="checkbox" className="size-5 accent-sea" checked={form.languages.includes(code)}
                     onChange={(event) => onChange({
                       languages: event.target.checked ? [...form.languages, code] : form.languages.filter((other) => other !== code),
                     })} />
              {spokenLanguage(code, language)}
            </label>
          ))}
        </div>
      </fieldset>
      <fieldset>
        <legend className="mb-1">{t('activity.fact.cancellationPolicy')}</legend>
        {policies.filter((policy) => policy !== 'TRIP' || nightsOf(form) > 0).map((policy) => (
          <label key={policy} className="flex min-h-11 items-start gap-3 py-2">
            <input type="radio" name="cancellationPolicy" value={policy} className="mt-0.5 size-5 shrink-0 accent-sea"
                   checked={form.cancellationPolicy === policy} onChange={() => onChange({ cancellationPolicy: policy })} />
            <span>{cancellation(policy)}</span>
          </label>
        ))}
      </fieldset>
      <ActivityNotice form={form} onChange={onChange} />
      <ActivityPickup form={form} onChange={onChange} />
    </section>
  );
}

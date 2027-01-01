import { useEffect, useRef, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Form, useSubmit } from 'react-router';
import { durations, filterNames, groups, nights, prices, spokenLanguages, withChosen, type Choices, type FilterName, type Filters } from '@/lib/searchFilters';
import { spokenLanguage } from '@shared/activity';
import { formatMoney } from '@shared/format';
import { nameOf } from '@shared/names';
import { useLanguage } from '@shared/useLanguage';

interface Props {
  filters: Filters;
  choices: Choices;
  /** The distance of "Near me", kept when another filter changes. */
  near: string;
  today: string;
  showsMap: boolean;
}

/** A plain form: the filters end up in the address, so a search can be shared, and it works without scripts. */
export function SearchFilters({ filters, choices: { categories, regions, destinations }, near, today, showsMap }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const submit = useSubmit();
  const form = useRef<HTMLFormElement>(null);

  // "Show all" and the back button change the address without this form.
  const started = useRef(false);
  useEffect(() => {
    const fields = filterNames.map((name) => ({ name, field: form.current?.elements.namedItem(name) }));
    if (!started.current) {
      started.current = true;
      // On a slow phone somebody chooses before the scripts have started. That choice counts, and typed words stay.
      if (fields.some(({ name, field }) => field instanceof HTMLSelectElement && field.value !== filters[name])) void submit(form.current, { preventScrollReset: true });
      return;
    }
    for (const { name, field } of fields) {
      if (field instanceof HTMLInputElement || field instanceof HTMLSelectElement) field.value = filters[name];
    }
  }, [filters, submit]);

  const field = (name: FilterName, control: ReactNode) => (
    <label key={name} className="filter"><span>{t(`activities.filter.${name}`)}</span>{control}</label>
  );
  const select = (name: FilterName, choices: [string, string][]) => field(name, (
    <select name={name} defaultValue={filters[name]} onChange={() => void submit(form.current, { preventScrollReset: true })}>
      <option value="">{t(`activities.any.${name}`)}</option>
      {choices.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
    </select>
  ));

  const region = regions.find(({ slug }) => slug === filters.region);
  const places = region ? destinations.filter(({ regionId }) => regionId === region.id) : destinations;
  return (
    <Form ref={form} role="search" autoComplete="off" className="z-10 border-b border-line bg-white sm:sticky sm:top-0">
      <div className="page flex gap-2 pt-3">
        <label className="filter min-w-0 flex-1 basis-60">
          <span>{t('activities.search')}</span>
          <input type="search" name="q" defaultValue={filters.q} maxLength={100} className="w-full" />
        </label>
        <button className="button">{t('activities.submit')}</button>
      </div>
      <div className="page flex gap-2 overflow-x-auto py-3">
        {field('date', <input type="date" name="date" min={today} defaultValue={filters.date} />)}
        {select('category', categories.map((category) => [category.code, nameOf(category, language)]))}
        {/* One is no choice yet. */}
        {regions.length > 1 && select('region', regions.map((one) => [one.slug, nameOf(one, language)]))}
        {destinations.length > 1 && select('destination', places.map((one) => [one.slug, nameOf(one, language)]))}
        {select('price', withChosen(prices, filters.price).map((price) => [String(price), t('activities.upTo', { price: formatMoney(price * 1000, 'TND', language) })]))}
        {select('duration', Object.keys(durations).map((name) => [name, t(`activities.duration.${name as keyof typeof durations}`)]))}
        {select('nights', Object.keys(nights).map((name) => [name, t(`activities.nights.${name as keyof typeof nights}`)]))}
        {select('people', withChosen(groups, filters.people).map((count) => [String(count), String(count)]))}
        {select('language', spokenLanguages.map((code) => [code, spokenLanguage(code, language)]))}
      </div>
      {destinations.length <= 1 && filters.destination && <input type="hidden" name="destination" value={filters.destination} />}
      {regions.length <= 1 && filters.region && <input type="hidden" name="region" value={filters.region} />}
      {near && <input type="hidden" name="near" value={near} />}
      {showsMap && <input type="hidden" name="map" value="1" />}
    </Form>
  );
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent, type InputHTMLAttributes } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { api } from '@shared/api/client';
import type { ManagedCategory, ManagedDestination, ManagedRegion } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { languageNames, languages, type Language } from '@shared/languages';
import { nameOf } from '@shared/names';
import { useLanguage } from '@shared/useLanguage';
import { dayOf, formatDate } from '@shared/format';
import { Loaded } from '../components/Loaded';

type Item = ManagedCategory | ManagedRegion | ManagedDestination;
type Kind = 'categories' | 'regions' | 'destinations';

const suffix: Record<Language, 'Fr' | 'Ar' | 'En'> = { fr: 'Fr', ar: 'Ar', en: 'En' };
const addressOf = (item: Item) => ('slug' in item ? item.slug : item.code);

export const CategoriesPage = () => <ManagedPage key="categories" kind="categories" />;
export const RegionsPage = () => <ManagedPage key="regions" kind="regions" />;
export const DestinationsPage = () => <ManagedPage key="destinations" kind="destinations" />;

/** Categories, regions and destinations: added, changed, put in order and ended on a date. Nothing is deleted: what has ended is in the archive. */
function ManagedPage({ kind }: { kind: Kind }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const path = `/admin/${kind}`;
  const query = useQuery({ queryKey: [path], queryFn: () => api<Item[]>(path) });
  const [open, setOpen] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const edit = (id: string | null) => { setOpen(id); setSaved(false); };
  const done = (changed: boolean) => {
    setOpen(null);
    setSaved(changed);
    if (!changed) return;
    void queries.invalidateQueries({ queryKey: [path] });
    // The choices in the forms of activities.
    void queries.invalidateQueries({ queryKey: [`/${kind}`] });
  };
  const badge = 'rounded bg-amber-100 px-2 text-sm font-normal text-amber-900';
  const [today] = useState(() => dayOf(Date.now()));
  return (
    <div className="max-w-3xl">
      <h1 className="mb-4 text-4xl">{t(`nav.admin/${kind}`)}</h1>
      <p className="mb-6 max-w-prose">{t(`managed.hint.${kind}`)}</p>
      <Loaded query={query}>
        {(items) => (
          <>
            {saved && <p role="status" className="mb-4 text-muted">{t('common.saved')}</p>}
            {open === 'new'
              ? <Editor kind={kind} order={Math.max(0, ...items.map((item) => item.sortOrder)) + 10} onDone={done} />
              : <button type="button" className="button mb-6" onClick={() => edit('new')}>{t(`managed.add.${kind}`)}</button>}
            <ul className="divide-y divide-line border-y border-line">
              {items.map((item) => (
                <li key={item.id} className="py-4">
                  {open === item.id ? <Editor kind={kind} item={item} order={item.sortOrder} onDone={done} /> : (
                    <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-2">
                      <div>
                        <h2 className="flex flex-wrap items-center gap-3 text-lg">
                          <bdi>{nameOf(item, language)}</bdi>
                          {item.validFrom > today && <span className={badge}>{t('managed.begins', { date: formatDate(item.validFrom, language) })}</span>}
                          {item.validTo && <span className={badge}>{t('managed.ends', { date: formatDate(item.validTo, language) })}</span>}
                        </h2>
                        <p className="text-sm text-muted"><bdi>{addressOf(item)}</bdi> · {'shown' in item ? t(item.shown ? 'managed.shown' : 'managed.hidden') : t('managed.activities', { number: item.publishedActivities })}</p>
                      </div>
                      <div className="flex flex-wrap gap-3">
                        {kind === 'destinations' && <Link className="button-quiet" to={`${item.id}/photos`}>{t('photos.title')} <span className="sr-only">{nameOf(item, language)}</span></Link>}
                        <button type="button" className="button-quiet" onClick={() => edit(item.id)}>{t('managed.change')} <span className="sr-only">{nameOf(item, language)}</span></button>
                      </div>
                    </div>
                  )}
                </li>
              ))}
            </ul>
          </>
        )}
      </Loaded>
    </div>
  );
}

interface EditorProps {
  kind: Kind;
  item?: Item;
  order: number;
  onDone: (changed: boolean) => void;
}

/** The limits are the ones of catalog-service, which checks them again. */
function Editor({ kind, item: current, order, onDone }: EditorProps) {
  const { t } = useTranslation();
  // As it was when the form opened. The list may load again meanwhile, and its newer version must not go with the older texts.
  const [item] = useState(current);
  const queries = useQueryClient();
  const path = `/admin/${kind}`;
  const described = item && 'slug' in item ? item : undefined;
  const destination = kind === 'destinations' ? (item as ManagedDestination | undefined) : undefined;
  const regions = useQuery({ queryKey: ['/admin/regions'], queryFn: () => api<ManagedRegion[]>('/admin/regions'), enabled: kind === 'destinations' });
  const language = useLanguage();
  const save = useMutation({
    mutationFn: (form: FormData) => {
      const { address, validFrom, validTo, sortOrder, latitude, longitude, ...texts } =
        Object.fromEntries([...form].map(([name, value]) => [name, String(value).trim()]));
      const content = {
        ...texts, validFrom: validFrom || null, validTo: validTo || null, sortOrder: Number(sortOrder),
        ...(kind === 'destinations' && { latitude: latitude ? Number(latitude) : null, longitude: longitude ? Number(longitude) : null }),
      };
      return item
        ? api(`${path}/${item.id}`, { method: 'PUT', body: JSON.stringify({ version: item.version, content }) })
        : api(path, { method: 'POST', body: JSON.stringify({ [kind === 'categories' ? 'code' : 'slug']: address, content }) });
    },
    onSuccess: () => onDone(true),
    onError: () => queries.invalidateQueries({ queryKey: [path] }),
  });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    save.mutate(new FormData(event.currentTarget));
  };
  const input = (name: string, label: string, value: string | number | null | undefined, rules: InputHTMLAttributes<HTMLInputElement>) => (
    <label key={name} className="block">
      <span className="mb-1 block">{label}</span>
      <input name={name} defaultValue={value ?? ''} className="input" {...rules} />
    </label>
  );
  return (
    <form onSubmit={submit} className="my-4 space-y-5" aria-label={item ? t('managed.change') : t(`managed.add.${kind}`)}>
      {!item && (
        <div>
          {input('address', t('managed.address'), '', {
            required: true, maxLength: kind === 'categories' ? 64 : 96, pattern: '[a-z0-9]+(-[a-z0-9]+)*', dir: 'ltr', title: t('managed.addressHint'), 'aria-describedby': 'address-hint',
          })}
          <p id="address-hint" className="mt-1 text-sm text-muted">{t('managed.addressHint')}</p>
        </div>
      )}
      {languages.map((language) => (
        <fieldset key={language} className="space-y-3 border-s-4 border-line ps-4">
          <legend className="font-medium" lang={language}>{languageNames[language]}</legend>
          {input(`name${suffix[language]}`, t('managed.name'), item?.[`name${suffix[language]}`], { required: true, maxLength: 100, dir: 'auto', lang: language })}
          {kind !== 'categories' && (
            <label className="block">
              <span className="mb-1 block">{t('managed.summary')}</span>
              <textarea name={`summary${suffix[language]}`} defaultValue={described?.[`summary${suffix[language]}`]} required maxLength={1000} rows={3}
                        dir="auto" lang={language} className="input" />
            </label>
          )}
        </fieldset>
      ))}
      {kind === 'destinations' && (
        <div className="grid gap-4 sm:grid-cols-2">
          <label className="block">
            <span className="mb-1 block">{t('managed.region')}</span>
            {/* The choices load after the form; the key makes the browser take the default again. */}
            <select key={regions.data ? 'loaded' : 'waiting'} name="regionId" defaultValue={destination?.regionId ?? ''} required className="input">
              <option value="">{t('managed.chooseRegion')}</option>
              {/* It stays in a region that has ended until somebody chooses another one. */}
              {regions.data && destination?.regionId && !regions.data.some(({ id }) => id === destination.regionId)
                && <option value={destination.regionId}>{t('managed.endedRegion')}</option>}
              {regions.data?.map((region) => <option key={region.id} value={region.id}>{nameOf(region, language)}</option>)}
            </select>
            <Failure error={regions.error} />
          </label>
          {input('governorate', `${t('managed.governorate')} (${t('common.optional')})`, destination?.governorate, { maxLength: 128, dir: 'auto' })}
          {input('latitude', `${t('activity.fact.latitude')} (${t('common.optional')})`, destination?.latitude, { type: 'number', min: -90, max: 90, step: 0.000001, dir: 'ltr' })}
          {input('longitude', `${t('activity.fact.longitude')} (${t('common.optional')})`, destination?.longitude, { type: 'number', min: -180, max: 180, step: 0.000001, dir: 'ltr' })}
        </div>
      )}
      {input('sortOrder', t('managed.order'), order, { type: 'number', required: true, min: 0, max: 100000, dir: 'ltr' })}
      <div className="grid gap-4 sm:grid-cols-2">
        {input('validFrom', t('managed.validFrom'), item?.validFrom, { type: 'date', 'aria-describedby': 'dates-hint' })}
        {input('validTo', `${t('managed.validTo')} (${t('common.optional')})`, item?.validTo, { type: 'date', 'aria-describedby': 'dates-hint' })}
      </div>
      <p id="dates-hint" className="max-w-prose text-sm text-muted">{t('managed.datesHint')} {t(`managed.endedHint.${kind}`)}</p>
      <div className="flex flex-wrap gap-3">
        <button className="button" disabled={save.isPending}>{t('common.save')}</button>
        <button type="button" className="button-quiet" onClick={() => onDone(false)}>{t('common.cancel')}</button>
      </div>
      <Failure error={save.error} />
    </form>
  );
}

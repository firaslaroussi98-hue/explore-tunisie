import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { pageLanguage, textLanguages, type TextLanguage } from '@shared/activity';
import type { ActivityText } from '@shared/api/types';
import { directionOf, languageNames } from '@shared/languages';
import { missingTexts, nightsOf, perDay, started, textFields, tripFields, type ActivityForm } from '../lib/activityForm';

interface Props {
  form: ActivityForm;
  onChange: (change: Partial<ActivityForm>) => void;
}

/** One language at a time: all fields in three languages would be a wall on a phone. */
export function ActivityTexts({ form, onChange }: Props) {
  const { t } = useTranslation();
  const [shown, setShown] = useState<TextLanguage>(form.originalLanguage);
  const language = pageLanguage(shown);
  const missing = missingTexts(form, shown);
  const empty = (one: TextLanguage) => !started(form, one);
  const [lodging, programme] = tripFields;
  const days = perDay(form, form.texts[shown].programme, '');
  const write = (name: keyof ActivityText, value: string | string[]) =>
    onChange({ texts: { ...form.texts, [shown]: { ...form.texts[shown], [name]: value } } });
  const state = (one: TextLanguage) =>
    one === form.originalLanguage ? 'original' : empty(one) ? 'absent' : missingTexts(form, one).length > 0 ? 'started' : 'done';

  return (
    <section className="space-y-5">
      <h2 className="text-2xl">{t('activity.texts')}</h2>
      <p className="text-muted">{t('activity.textsHint')}</p>
      <div role="group" aria-label={t('activity.textLanguage')} className="flex flex-wrap gap-2">
        {textLanguages.map((one) => (
          <button key={one} type="button" aria-pressed={one === shown} onClick={() => setShown(one)}
                  className="button-quiet flex-col py-1 aria-pressed:bg-sea aria-pressed:text-white">
            <span lang={pageLanguage(one)}>{languageNames[pageLanguage(one)]}</span>
            <span className="text-xs">{t(`activity.translation.${state(one)}`)}</span>
          </button>
        ))}
      </div>
      {shown !== form.originalLanguage && (
        <button type="button" className="min-h-11 cursor-pointer text-start text-sea underline" onClick={() => onChange({ originalLanguage: shown })}>
          {t('activity.makeOriginal')}
        </button>
      )}
      {[...textFields, ...(nightsOf(form) > 0 ? [lodging] : [])].map(({ name, required, rows, max }) => {
        const common = {
          id: `text-${name}`, name, maxLength: max, lang: language, dir: directionOf(language), className: 'input',
          value: form.texts[shown][name] ?? '', 'aria-invalid': !empty(shown) && missing.includes(name) ? true : undefined,
          'aria-describedby': `${name}-hint`,
          onChange: (event: { target: { value: string } }) => write(name, event.target.value),
        };
        return (
          <div key={name}>
            <label htmlFor={`text-${name}`} className="mb-1 block">
              {t(`activity.text.${name}`)}
              {!required && <span className="text-muted"> · {t('common.optional')}</span>}
            </label>
            {rows === 1 ? <input {...common} /> : <textarea rows={rows} {...common} />}
            <span id={`${name}-hint`} className="text-sm text-muted">{t(`activity.hint.${name}`)}</span>
          </div>
        );
      })}
      {days.length > 0 && (
        <fieldset className="space-y-4">
          <legend className="mb-1">{t('activity.text.programme')}</legend>
          <p className="text-sm text-muted">{t('activity.hint.programme')}</p>
          {days.map((written, index) => (
            <label key={index} className="block"><span className="mb-1 block">{t('activity.day', { day: index + 1 })}</span>
              <textarea rows={programme.rows} maxLength={programme.max} lang={language} dir={directionOf(language)} className="input" value={written}
                        aria-invalid={!empty(shown) && !written.trim() ? true : undefined}
                        onChange={(event) => write('programme', days.map((other, one) => (one === index ? event.target.value : other)))} />
            </label>
          ))}
        </fieldset>
      )}
    </section>
  );
}

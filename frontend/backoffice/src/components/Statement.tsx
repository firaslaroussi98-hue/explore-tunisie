import { useMutation } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { apiFile } from '@shared/api/client';
import { Failure } from '@shared/components/Failure';
import { dayOf, formatMonth } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { addMonths } from '../lib/month';

const listed = 36;
/** The service gives this many at once. */
const most = 24;

/** Every line of some months in one file, for the accountant. */
export function Statement() {
  const { t } = useTranslation();
  const language = useLanguage();
  const [current] = useState(() => dayOf(Date.now()).slice(0, 7));
  const [from, setFrom] = useState(current);
  const [to, setTo] = useState(current);
  const wrong = from > to || addMonths(from, most) <= to;
  const download = useMutation({
    mutationFn: async () => {
      const file = URL.createObjectURL(await apiFile(`/provider/earnings/statement?from=${from}&to=${to}&language=${language}`));
      const link = Object.assign(document.createElement('a'), { href: file, download: `statement-${from}-${to}.csv` });
      link.click();
      setTimeout(() => URL.revokeObjectURL(file), 10_000);
    },
  });
  const submit = (event: FormEvent) => { event.preventDefault(); if (!wrong) download.mutate(); };
  const month = (label: string, value: string, change: (month: string) => void) => (
    <label className="grow basis-40"><span className="mb-1 block">{label}</span>
      <select value={value} onChange={(event) => change(event.target.value)} className="input">
        {Array.from({ length: listed }, (_, index) => addMonths(current, -index)).map((one) => <option key={one} value={one}>{formatMonth(one, language)}</option>)}
      </select>
    </label>
  );
  return (
    <section className="mt-12 max-w-xl space-y-4">
      <h2 className="text-2xl">{t('statement.title')}</h2>
      <p className="text-muted">{t('statement.hint')}</p>
      <form onSubmit={submit} className="flex flex-wrap items-end gap-4">
        {month(t('statement.from'), from, setFrom)}
        {month(t('statement.to'), to, setTo)}
        <button className="button" disabled={wrong || download.isPending}>{t('statement.download')}</button>
      </form>
      {wrong && <p role="alert" className="text-red-800">{t('statement.wrong', { most })}</p>}
      <Failure error={download.error} />
    </section>
  );
}

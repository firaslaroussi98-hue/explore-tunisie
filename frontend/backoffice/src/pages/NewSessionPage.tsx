import { useMutation, useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import type { ActivityLine, CreateSession, Page, ProviderSession } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { Notice } from '@shared/components/Notice';
import { dayOf, formatDay, formatMoney, parseDinars } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from '../components/Loaded';
import { addDays } from '../lib/month';

export function NewSessionPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useQuery({ queryKey: ['/provider/activities', 'all'], queryFn: () => api<Page<ActivityLine>>('/provider/activities?size=100') });
  return (
    <div className="max-w-2xl">
      <p className="mb-4"><Link className="text-sea underline" to={`/${language}/sessions`}>{t('nav.sessions')}</Link></p>
      <h1 className="mb-8 text-4xl">{t('sessions.new')}</h1>
      <Loaded query={query}>
        {({ items }) => {
          const published = items.filter(({ status }) => status === 'PUBLISHED');
          return published.length ? <SessionForm activities={published} /> : <Notice>{t('sessions.noActivity')}</Notice>;
        }}
      </Loaded>
    </div>
  );
}

function SessionForm({ activities }: { activities: ActivityLine[] }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const navigate = useNavigate();
  const [search] = useSearchParams();
  const [today] = useState(() => dayOf(Date.now()));
  const asked = search.get('day') ?? '';
  const [activityId, setActivity] = useState(activities.length === 1 ? activities[0]!.id : '');
  const [day, setDay] = useState(/^\d{4}-\d\d-\d\d$/.test(asked) ? asked : '');
  const [time, setTime] = useState('');
  const [capacity, setCapacity] = useState('');
  const [price, setPrice] = useState('');
  const [weeks, setWeeks] = useState('1');
  const activity = activities.find(({ id }) => id === activityId);
  const create = useMutation({
    mutationFn: (request: CreateSession) => api<ProviderSession[]>(`/provider/activities/${activityId}/schedules`, { method: 'POST', body: JSON.stringify(request) }),
    onSuccess: () => navigate(`/${language}/sessions?month=${day.slice(0, 7)}`),
  });
  const times = Math.min(52, Math.max(1, Number(weeks) || 1));
  const priceAmount = price.trim() ? parseDinars(price) : undefined;
  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    if (priceAmount === null) return;
    create.mutate({ startAt: `${day}T${time}:00`, capacity: Number(capacity), priceAmount, repeatWeeks: times - 1 });
  };
  const number = { type: 'number', inputMode: 'numeric', step: 1, dir: 'ltr', className: 'input' } as const;
  return (
    <form onSubmit={onSubmit} className="space-y-6">
      <label className="block"><span className="mb-1 block">{t('sessions.activity')}</span>
        <select required value={activityId} onChange={(event) => setActivity(event.target.value)} className="input">
          <option value="" disabled>{t('common.choose')}</option>
          {activities.map(({ id, title }) => <option key={id} value={id}>{title}</option>)}
        </select>
      </label>
      <div className="flex flex-wrap gap-4">
        <label className="flex-1 basis-40"><span className="mb-1 block">{t('sessions.day')}</span>
          <input type="date" required min={today} dir="ltr" value={day} onChange={(event) => setDay(event.target.value)} className="input" />
        </label>
        <label className="flex-1 basis-40"><span className="mb-1 block">{t('sessions.time')}</span>
          <input type="time" required dir="ltr" value={time} onChange={(event) => setTime(event.target.value)} className="input" />
        </label>
      </div>
      <p className="text-sm text-muted">{t('sessions.closes')}</p>
      <label className="block"><span className="mb-1 block">{t('sessions.capacity')}</span>
        <input {...number} required min={1} max={500} value={capacity} onChange={(event) => setCapacity(event.target.value)} />
      </label>
      <label className="block"><span className="mb-1 block">{t('sessions.price')} ({t('common.optional')})</span>
        <input inputMode="decimal" dir="ltr" pattern="\d{1,6}([.,]\d{1,3})?" title={t('activity.priceFormat')} value={price} onChange={(event) => setPrice(event.target.value)} className="input" />
        <span className="mt-1 block text-sm text-muted">
          {activity?.priceAmount != null ? t('sessions.priceHint', { price: formatMoney(activity.priceAmount, activity.priceCurrency, language) }) : t('sessions.priceHintAny')}
        </span>
      </label>
      <label className="block"><span className="mb-1 block">{t('sessions.weeks')}</span>
        <input {...number} required min={1} max={52} value={weeks} onChange={(event) => setWeeks(event.target.value)} />
        <span role="status" className="mt-1 block text-sm text-muted">
          {times > 1 && day ? t('sessions.until', { day: formatDay(addDays(day, 7 * (times - 1)), language), times }) : t('sessions.once')}
        </span>
      </label>
      <button className="button" disabled={create.isPending}>{t('sessions.create')}</button>
      <Failure error={create.error} />
    </form>
  );
}

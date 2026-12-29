import { useQuery } from '@tanstack/react-query';
import { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { Euros } from '@/components/Euros';
import { positionHeader } from '@/lib/position';
import { textFor } from '@shared/activity';
import { api } from '@shared/api/client';
import type { ActivityDetail, ActivityPosition } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { formatLength, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

/** More at one point would hide the list below. */
const most = 8;

/** Every activity of a search on the map of Tunisia. The list on the page has the same ones, for keyboards, screen readers and old browsers. */
export function ActivityMap({ query, position }: { query: string; position: string | null }) {
  const { t, i18n } = useTranslation();
  const language = useLanguage();
  const container = useRef<HTMLDivElement>(null);
  const [state, setState] = useState<'loading' | 'ready' | 'failed'>('loading');
  const [attempt, setAttempt] = useState(0);
  const [chosen, setChosen] = useState<string[]>([]);
  const positions = useQuery({
    queryKey: ['positions', query, position],
    queryFn: () => api<ActivityPosition[]>(`/activities/positions?${query}`, position ? { headers: positionHeader(position) } : {}),
    staleTime: 60_000,
  });
  const { data } = positions;

  useEffect(() => {
    if (!data || !container.current) return;
    const place = container.current;
    let gone = false;
    let remove = () => {};
    setState('loading');
    setChosen([]);
    void import('@/lib/tunisiaMap.client').then(({ drawMap }) => {
      if (gone) return;
      remove = drawMap(place, {
        language,
        positions: data,
        words: {
          'Map.Title': i18n.t('map.canvas'),
          'NavigationControl.ZoomIn': i18n.t('map.zoomIn'),
          'NavigationControl.ZoomOut': i18n.t('map.zoomOut'),
          'CooperativeGesturesHandler.WindowsHelpText': i18n.t('map.windows'),
          'CooperativeGesturesHandler.MacHelpText': i18n.t('map.mac'),
          'CooperativeGesturesHandler.MobileHelpText': i18n.t('map.mobile'),
        },
        onChoose: setChosen,
        onReady: () => setState('ready'),
        onFailed: () => setState('failed'),
      });
    }).catch(() => { if (!gone) setState('failed'); });
    return () => { gone = true; remove(); };
  }, [data, language, i18n, attempt]);

  const retry = () => {
    setState('loading');
    setAttempt(attempt + 1);
    if (positions.isError) void positions.refetch();
  };

  const failed = positions.isError || state === 'failed';
  return (
    <section aria-label={t('map.title')} className="mb-12">
      {failed ? <Notice onRetry={retry}>{t('map.failed')}</Notice> : (
        <>
          <div className="relative">
            <div ref={container} data-map={state} className="h-[60svh] max-h-[36rem] min-h-80 w-full overflow-hidden rounded-sm bg-surf" />
            {state === 'loading' && <p role="status" className="pointer-events-none absolute inset-0 grid place-items-center">{t('map.loading')}</p>}
          </div>
          <p className="mt-1 text-xs text-muted">
            {t('map.credit')} <a className="underline" href="https://www.openstreetmap.org/copyright"><bdi>© OpenStreetMap</bdi></a>
          </p>
          {data && <p className="mt-2 text-sm text-muted">{data.length === 0 ? t('map.nothing') : t('map.hint')} {data.some(({ ofPlace }) => ofPlace) && t('map.ofPlace')}</p>}
          <Chosen key={chosen.join()} activities={chosen} onClose={() => setChosen([])} />
        </>
      )}
    </section>
  );
}

function Chosen({ activities, onClose }: { activities: string[]; onClose: () => void }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const shown = activities.slice(0, most);
  const { data, isError } = useQuery({
    queryKey: ['chosen', shown],
    queryFn: () => Promise.all(shown.map((id) => api<ActivityDetail>(`/activities/${id}`))),
    enabled: shown.length > 0,
    staleTime: 60_000,
  });
  return (
    <div role="status">
      {isError && <div className="mt-4"><Notice>{t('error.unavailable')}</Notice></div>}
      {data && shown.length > 0 && (
        <div className="mt-4 border-s-4 border-mark bg-white ps-4">
          <div className="flex items-center justify-between gap-4">
            <h2 className="text-lg">{t('map.chosen')}</h2>
            <button type="button" className="button-quiet" onClick={onClose}>{t('map.close')}</button>
          </div>
          <ul className="divide-y divide-line">
            {data.map(({ id, texts, originalLanguage, durationMinutes, trip, priceAmount, priceCurrency }) => {
              const { text, language: written } = textFor(texts, originalLanguage, language);
              return (
                <li key={id} className="py-3">
                  <Link className="font-medium text-sea underline underline-offset-4" to={`/${language}/activities/${id}`}><bdi lang={written}>{text?.title}</bdi></Link>
                  <p className="text-muted">{formatLength(durationMinutes, trip?.nights, language)} · {formatMoney(priceAmount, priceCurrency, language)} <Euros of={priceAmount} /> {t('activity.perPerson')}</p>
                </li>
              );
            })}
          </ul>
          {activities.length > most && <p className="pb-2 text-sm text-muted">{t('map.more', { number: activities.length - most })}</p>}
        </div>
      )}
    </div>
  );
}

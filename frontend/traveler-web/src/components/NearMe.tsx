import { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useLocation, useNavigate, useSearchParams } from 'react-router';
import { distances, usualDistance } from '@/lib/searchFilters';
import { findPosition, forgetPosition } from '@/lib/position';

/**
 * Asks where the visitor is only after a click. The address of the page gets the distance, never the position: after a reload the page
 * asks again.
 */
export function NearMe({ near, active }: { near: string; active: boolean }) {
  const { t } = useTranslation();
  const [search] = useSearchParams();
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [state, setState] = useState<'idle' | 'finding' | 'denied'>('idle');
  // The answer may take a while. Until then the visitor may change the search, or leave.
  const latest = useRef<URLSearchParams | null>(search);
  useEffect(() => {
    latest.current = search;
    return () => { latest.current = null; };
  }, [search]);
  const go = (distance: string, from = search) => {
    const next = new URLSearchParams(from);
    next.delete('page');
    if (distance) next.set('near', distance); else next.delete('near');
    void navigate(`?${next}`, { preventScrollReset: true });
  };
  const find = async () => {
    setState('finding');
    try {
      await findPosition();
      setState('idle');
      // For a moment the address is already that of the next page while this one is still here.
      if (latest.current && window.location.pathname === pathname) go(latest.current.get('near') || String(usualDistance), latest.current);
    } catch {
      setState('denied');
    }
  };
  if (active) {
    return (
      <div className="mb-8 flex flex-wrap items-end gap-3">
        <label className="filter">
          <span>{t('near.label')}</span>
          <select value={near} onChange={(event) => go(event.target.value)}>
            {distances.map((km) => <option key={km} value={km}>{t('near.within', { km })}</option>)}
          </select>
        </label>
        <button type="button" className="button-quiet" onClick={() => { forgetPosition(); go(''); }}>{t('near.stop')}</button>
      </div>
    );
  }
  return (
    <div className="mb-8">
      <button type="button" className="button-quiet" disabled={state === 'finding'} aria-describedby="near-hint" onClick={() => void find()}>{t('near.button')}</button>
      <p id="near-hint" className="mt-2 max-w-prose text-sm text-muted">{near && `${t('near.again')} `}{t('near.hint')}</p>
      <p role="status">{state === 'finding' ? t('near.finding') : state === 'denied' ? t('near.denied') : ''}</p>
    </div>
  );
}

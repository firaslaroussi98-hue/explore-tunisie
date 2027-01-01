import { useQuery } from '@tanstack/react-query';
import { createContext, use, useEffect, useState, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { useSearchParams } from 'react-router';
import { arrive, carry, forget, remember, remembered, type Visit } from '@/lib/hotel';
import { api, ApiError } from '@shared/api/client';
import type { PublicPartner } from '@shared/api/types';

interface Hotel {
  visit: Visit | null;
  /** Unknown while it loads, and for a link that does not work: then nothing counts. */
  name: string | undefined;
  answer: (step: 'visit' | 'remembered' | 'off') => void;
}

const Context = createContext<Hotel>({ visit: null, name: undefined, answer: () => undefined });

export function HotelProvider({ children }: { children: ReactNode }) {
  const [params] = useSearchParams();
  const linked = params.get('hotel');
  const via = params.get('via');
  const [visit, setVisit] = useState<Visit | null>(null);
  // The cookie can only be read in the browser, after the page of the server is there.
  // eslint-disable-next-line react-hooks/set-state-in-effect
  useEffect(() => setVisit((before) => arrive(before, linked, via, remembered())), [linked, via]);
  const code = visit?.step === 'off' ? undefined : visit?.code;
  const { data, error } = useQuery({
    queryKey: ['hotel', code], enabled: code !== undefined, staleTime: Infinity, retry: 1,
    queryFn: () => api<PublicPartner>(`/partners/${code}`),
  });
  const replaced = data !== undefined && visit?.step !== 'remembered';
  const gone = visit?.step === 'remembered' && error instanceof ApiError && error.status === 404;
  // Another link was opened, or the hotel is no partner any more: the old agreement ends.
  useEffect(() => { if (replaced || gone) forget(); }, [replaced, gone, code]);
  const answer: Hotel['answer'] = (step) => {
    if (!visit) return;
    if (step === 'remembered') remember(visit.code);
    else forget();
    setVisit({ code: visit.code, step });
  };
  return <Context value={{ visit, name: code === undefined ? undefined : data?.name, answer }}>{children}</Context>;
}

/** The hotel that gets a share of a booking made now. The traveler must have read it: without a name there is no code. */
export function useHotel() {
  const { visit, name, answer } = use(Context);
  return { code: name === undefined ? undefined : visit?.code, name, stop: () => answer('off') };
}

/** For links to the login and to another language, which load a new page. */
export function useCarry() {
  const { visit } = use(Context);
  return (path: string) => carry(path, visit);
}

/** Both answers look the same: nobody is pushed to say yes. */
export function HotelQuestion() {
  const { t } = useTranslation();
  const { visit, name, answer } = use(Context);
  if (visit?.step !== 'asking' || !name) return null;
  return (
    <section aria-label={t('hotel.title')} className="on-light sticky bottom-0 z-30 border-t border-line bg-white py-4">
      <div className="page flex flex-wrap items-center gap-x-8 gap-y-3">
        <div className="min-w-0 flex-1 basis-80 space-y-1 text-sm">
          <p>{t('hotel.share', { hotel: name })}</p>
          <p className="font-medium">{t('hotel.question')}</p>
        </div>
        <div className="flex flex-wrap gap-3">
          <button type="button" className="button-quiet" onClick={() => answer('remembered')}>{t('hotel.yes')}</button>
          <button type="button" className="button-quiet" onClick={() => answer('visit')}>{t('hotel.no')}</button>
        </div>
      </div>
    </section>
  );
}

/** Beside a booking and in the privacy text: what the hotel gets, and the way to take it back. */
export function HotelNote({ className = '' }: { className?: string }) {
  const { t } = useTranslation();
  const { name, stop } = useHotel();
  if (!name) return null;
  return (
    <div className={`text-sm ${className}`}>
      <p>{t('hotel.share', { hotel: name })}</p>
      <button type="button" className="min-h-11 cursor-pointer text-start text-sea underline underline-offset-4" onClick={stop}>{t('hotel.stop')}</button>
    </div>
  );
}

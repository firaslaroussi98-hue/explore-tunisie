import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';
import { api } from '@shared/api/client';
import type { ProviderBooking, ProviderSession } from '@shared/api/types';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { Notice } from '@shared/components/Notice';
import { dayOf, formatDateTime, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from '../components/Loaded';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { Status } from '../components/Status';

export function SessionPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const { id = '' } = useParams();
  const path = `/provider/schedules/${encodeURIComponent(id)}`;
  const session = useQuery({ queryKey: [path], queryFn: () => api<ProviderSession>(path) });
  const bookings = useQuery({ queryKey: [path, 'bookings'], queryFn: () => api<ProviderBooking[]>(`${path}/bookings`), refetchInterval: 60_000 });
  return (
    <div className="max-w-3xl">
      <p className="mb-4"><Link className="text-sea underline" to={`/${language}/sessions${session.data ? `?month=${dayOf(session.data.startAt).slice(0, 7)}` : ''}`}>{t('nav.sessions')}</Link></p>
      <Loaded query={session}>{(loaded) => <Session session={loaded} path={path} />}</Loaded>
      <section className="mt-12">
        <h2 className="mb-4 text-2xl">{t('nav.bookings')}</h2>
        <Loaded query={bookings}>
          {(all) => (all.length === 0 ? <Notice>{t('sessions.noBookings')}</Notice> : (
            <ul className="divide-y divide-line border-y border-line">
              {all.map((booking) => <li key={booking.id} className="py-4"><Booking booking={booking} sessionPath={path} /></li>)}
            </ul>
          ))}
        </Loaded>
      </section>
    </div>
  );
}

function Session({ session, path }: { session: ProviderSession; path: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const [capacity, setCapacity] = useState(String(session.capacity));
  const act = useMutation({
    mutationFn: ({ action, method = 'POST', body }: { action: string; method?: string; body?: object }) =>
      api<ProviderSession>(`${path}/${action}`, { method, body: body && JSON.stringify(body) }),
    onSuccess: (changed) => {
      queries.setQueryData([path], changed);
      setCapacity(String(changed.capacity));
      void queries.invalidateQueries({ queryKey: [path, 'bookings'] });
      void queries.invalidateQueries({ queryKey: ['/provider/schedules'] });
    },
    onError: () => void queries.invalidateQueries({ queryKey: [path] }),
  });
  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    act.mutate({ action: 'capacity', method: 'PUT', body: { capacity: Number(capacity) } });
  };
  // The service decides; this only hides what it would refuse.
  const [opened] = useState(() => Date.now());
  const coming = Date.parse(session.startAt) > opened;
  const canChange = coming && session.status !== 'CANCELLED';
  const canCancel = Date.parse(session.endAt) > opened && session.status !== 'CANCELLED';
  return (
    <div className="space-y-8">
      <div className="space-y-3">
        <h1 className="text-4xl"><bdi>{session.activityTitle}</bdi></h1>
        <p className="text-lg first-letter:uppercase">{formatDateTime(session.startAt, language)}</p>
        {(coming || session.status !== 'OPEN') && <Status of="session" value={session.status} />}
        {!session.activityAvailable && <Notice>{t('sessions.unavailable')}</Notice>}
      </div>
      <dl className="grid gap-x-8 gap-y-4 sm:grid-cols-3">
        <div><dt className="text-muted">{t('sessions.places')}</dt><dd className="font-medium">{t('sessions.taken', { reserved: session.reserved, capacity: session.capacity })}</dd></div>
        <div><dt className="text-muted">{t('activity.fact.price')}</dt><dd className="font-medium">{formatMoney(session.priceAmount, session.priceCurrency, language)}</dd></div>
        <div><dt className="text-muted">{t('sessions.closesAt')}</dt><dd className="font-medium">{formatDateTime(session.bookingClosesAt, language)}</dd></div>
      </dl>
      {canChange && (
        <>
          <form onSubmit={onSubmit} className="flex flex-wrap items-end gap-3">
            <label className="basis-40"><span className="mb-1 block">{t('sessions.capacity')}</span>
              <input type="number" inputMode="numeric" step={1} dir="ltr" required min={Math.max(1, session.reserved)} max={session.maxParticipants} value={capacity}
                     onChange={(event) => setCapacity(event.target.value)} className="input" />
            </label>
            <button className="button-quiet" disabled={act.isPending || capacity === String(session.capacity)}>{t('common.save')}</button>
          </form>
          <div>
            {session.status === 'OPEN'
              ? <ConfirmDialog action={t('sessions.close')} question={t('sessions.closeHint')} disabled={act.isPending} onConfirm={() => act.mutate({ action: 'closing' })} />
              : <button type="button" className="button-quiet" disabled={act.isPending} onClick={() => act.mutate({ action: 'reopening' })}>{t('sessions.reopen')}</button>}
          </div>
        </>
      )}
      {canCancel && (
        <ReasonDialog action={t('sessions.cancel')} hint={t('sessions.cancelHint')} warning={t('sessions.cancelWarning')} maxLength={500} disabled={act.isPending}
                      onConfirm={(reason) => act.mutate({ action: 'cancellation', body: { reason } })} />
      )}
      <Failure error={act.error} />
    </div>
  );
}

function Booking({ booking, sessionPath }: { booking: ProviderBooking; sessionPath: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const act = useMutation({
    mutationFn: (action: string) => api<ProviderBooking>(`/provider/bookings/${booking.id}/${action}`, { method: 'POST' }),
    onSettled: () => queries.invalidateQueries({ queryKey: [sessionPath, 'bookings'] }),
  });
  const [opened] = useState(() => Date.now());
  const ended = Date.parse(booking.sessionEndAt) < opened;
  return (
    <div className="flex flex-wrap items-start justify-between gap-x-6 gap-y-3">
      <div>
        <h3 className="text-lg"><bdi>{booking.contactName ?? t('bookings.notPaid')}</bdi></h3>
        {booking.contactPhone && <p><a className="inline-flex min-h-6 items-center text-sea underline" dir="ltr" href={`tel:${booking.contactPhone.replace(/[^+\d]/g, '')}`}>{booking.contactPhone}</a></p>}
        <p className="text-muted">
          {t('bookings.adults', { number: booking.adults })}{booking.children > 0 && ` · ${t('bookings.children', { number: booking.children })}`} · {formatMoney(booking.totalAmount, booking.totalCurrency, language)}
        </p>
      </div>
      <Status of="booking" value={booking.status} />
      {booking.pickup && (
        <p className="w-full border-s-4 border-line ps-4">
          <span className="font-medium">{t('bookings.pickup')}</span><br />
          <span className="inline-block first-letter:uppercase">{formatDateTime(booking.pickup.at, language)}</span> · <bdi>{booking.pickup.place}</bdi><br />
          {booking.pickup.address && <bdi>{booking.pickup.address}</bdi>}
        </p>
      )}
      {booking.status === 'CONFIRMED' && ended && (
        <div className="flex w-full flex-wrap gap-3">
          <button type="button" className="button-quiet" disabled={act.isPending} onClick={() => act.mutate('completion')}>{t('bookings.came')}</button>
          <ConfirmDialog action={t('bookings.noShow')} question={t('bookings.noShowHint')} disabled={act.isPending} onConfirm={() => act.mutate('no-show')} />
        </div>
      )}
      <Failure error={act.error} />
    </div>
  );
}
